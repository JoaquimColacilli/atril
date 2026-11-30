using System.Globalization;
using System.Net;
using System.Security.Claims;
using System.Text.Json;
using System.Text.RegularExpressions;
using Atril.Core.Devices;
using Atril.Core.Live;
using Atril.Core.Pairing;
using Atril.Core.Presentation;
using Atril.Core.Protocol;
using Atril.Core.Security;
using Atril.Core.State;
using Atril.Server.Authentication;
using Atril.Server.Images;
using Atril.Server.Pipeline;
using Atril.Server.Streaming;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Http;
using Microsoft.AspNetCore.Http.HttpResults;
using Microsoft.AspNetCore.Routing;
using Microsoft.Extensions.Logging;
using Microsoft.Net.Http.Headers;

namespace Atril.Server;

internal static partial class Endpoints
{
    private const int MaxDeviceNameLength = 63;

    public static void Map(WebApplication app)
    {
        var v1 = app.MapGroup("/v1");
        v1.MapGet("/health", Health);
        v1.MapGet("/hello", Hello);
        v1.MapPost("/pair", PairAsync).RequireRateLimiting(AtrilServer.PairRateLimitPolicy);

        var secured = v1.MapGroup(string.Empty).RequireAuthorization();
        secured.MapGet("/state", State);
        secured.MapGet("/events", Events);
        secured.MapGet("/presentations/{presentationId}/slides/{index:int}.png", SlideImage);
        secured.MapGet("/live/{captureId}.jpg", LiveImage);
        secured.MapDelete("/devices/self", Unpair);

        app.MapFallback(() => Problems.Result(Problems.NotFound()));
    }

    private static JsonHttpResult<HealthResponse> Health(HttpContext context, TimeProvider time)
    {
        context.Response.Headers.AccessControlAllowOrigin = "*";
        return TypedResults.Json(new HealthResponse("ok", time.GetUtcNow()), AtrilJsonContext.Default.HealthResponse);
    }

    private static JsonHttpResult<HelloResponse> Hello(StateStore state) =>
        TypedResults.Json(
            new HelloResponse(ProtocolVersion.Current, ProtocolVersion.Minimum, state.Current.Host, new PairingInfo(PairingMethod.Code)),
            AtrilJsonContext.Default.HelloResponse);

    private static async Task<IResult> PairAsync(
        HttpContext context,
        PairingCodeIssuer pairing,
        PairingAttemptLimiter limiter,
        IDeviceRegistry devices,
        StateStore state,
        ILogger<PairingCodeIssuer> logger)
    {
        if (RequestsNewerProtocol(context, logger))
        {
            return Problems.Result(Problems.IncompatibleProtocol());
        }

        if (!context.Request.HasJsonContentType())
        {
            return Problems.Result(Problems.BadRequest());
        }

        var remote = context.Connection.RemoteIpAddress ?? IPAddress.None;
        if (!limiter.TryBegin(remote, out var retryAfter))
        {
            var blocked = Problems.TooManyAttempts(context, retryAfter);
            ServerLog.PairingBlocked(logger, remote, blocked.RetryAfterSeconds ?? 0);
            return Problems.Result(blocked);
        }

        PairRequest? request;
        try
        {
            request = await JsonSerializer.DeserializeAsync(context.Request.Body, AtrilJsonContext.Default.PairRequest, context.RequestAborted);
        }
        catch (JsonException)
        {
            return Problems.Result(Problems.BadRequest());
        }

        if (request is null || !IsValidDevice(request.Device))
        {
            return Problems.Result(Problems.BadRequest());
        }

        if (!CodeFormat().IsMatch(request.Code) || !pairing.TryConsume(request.Code))
        {
            ServerLog.PairingFailed(logger, remote);
            return Problems.Result(Problems.InvalidCode());
        }

        limiter.Succeeded(remote);
        var token = AccessToken.Create();
        var device = request.Device with { Name = Truncate(request.Device.Name.Trim()) };
        devices.Pair(device, token);
        ServerLog.Paired(logger, device.Id, device.Name, remote);
        if (device.Platform == DevicePlatform.Web)
        {
            context.Response.Cookies.Append(TokenAuthenticationHandler.CookieName, token, TokenCookie(TimeSpan.FromDays(400)));
        }

        return TypedResults.Json(new PairResponse(token, state.Current.Host), AtrilJsonContext.Default.PairResponse);
    }

    private static JsonHttpResult<StateSnapshot> State(StateStore state) =>
        TypedResults.Json(state.Current, AtrilJsonContext.Default.StateSnapshot);

    private static IResult Events(HttpContext context, StateStore state, TimeProvider time, ConnectionTracker connections, ILogger<ConnectionTracker> logger)
    {
        if (RequestsNewerProtocol(context, logger))
        {
            return Problems.Result(Problems.IncompatibleProtocol());
        }

        var deviceId = DeviceId(context.User);
        ServerLog.StreamOpened(logger, deviceId);
        var lease = connections.Open(deviceId, context.RequestAborted);
        return TypedResults.ServerSentEvents(EventStream.Read(state, time, lease));
    }

    private static IResult SlideImage(
        string presentationId,
        int index,
        HttpContext context,
        StateStore state,
        IPresentationSource presentations,
        SlideImageTags tags,
        ILogger<SlideImageTags> logger)
    {
        if (index < 1 || !PresentationIdFormat().IsMatch(presentationId))
        {
            return Problems.Result(Problems.NotFound());
        }

        if (state.Current.Presentation is { } current && current.Id == presentationId && index > current.SlideCount)
        {
            return Problems.Result(Problems.NotFound());
        }

        var path = presentations.FindSlideImage(presentationId, index);
        if (path is null || !File.Exists(path))
        {
            presentations.Prioritize(presentationId, index);
            ServerLog.ImageMissing(logger, presentationId, index);
            return Problems.Result(Problems.NotFound());
        }

        context.Response.Headers.CacheControl = "private, max-age=31536000, immutable";
        return TypedResults.PhysicalFile(path, "image/png", entityTag: tags.For(path));
    }

    private static IResult LiveImage(string captureId, HttpContext context, LiveCaptures captures)
    {
        if (!captures.TryGet(captureId, out var capture))
        {
            return Problems.Result(Problems.NotFound());
        }

        context.Response.Headers.CacheControl = "private, max-age=31536000, immutable";
        return TypedResults.Bytes(capture.Bytes, capture.ContentType, entityTag: new EntityTagHeaderValue($"\"{capture.Id}\""));
    }

    private static NoContent Unpair(HttpContext context, IDeviceRegistry devices, ILogger<ConnectionTracker> logger)
    {
        var deviceId = DeviceId(context.User);
        devices.Remove(deviceId);
        ServerLog.Unpaired(logger, deviceId);
        if (context.Request.Cookies.ContainsKey(TokenAuthenticationHandler.CookieName))
        {
            context.Response.Cookies.Delete(TokenAuthenticationHandler.CookieName, TokenCookie(null));
        }
        return TypedResults.NoContent();
    }

    private static CookieOptions TokenCookie(TimeSpan? maxAge) => new()
    {
        HttpOnly = true,
        SameSite = Microsoft.AspNetCore.Http.SameSiteMode.Strict,
        Path = "/",
        Secure = false,
        IsEssential = true,
        MaxAge = maxAge,
    };

    private static bool RequestsNewerProtocol(HttpContext context, ILogger logger)
    {
        string? header = context.Request.Headers[ProtocolVersion.HeaderName];
        if (header is null)
        {
            return false;
        }

        if (int.TryParse(header, NumberStyles.None, CultureInfo.InvariantCulture, out var protocol) && protocol <= ProtocolVersion.Current)
        {
            return false;
        }

        ServerLog.IncompatibleClient(logger, header);
        return true;
    }

    private static string DeviceId(ClaimsPrincipal user) =>
        user.FindFirstValue(TokenAuthenticationHandler.DeviceClaim) ?? throw new InvalidOperationException("Authenticated request without device.");

    private static bool IsValidDevice(DeviceInfo? device) =>
        device is not null
        && DeviceIdFormat().IsMatch(device.Id)
        && !string.IsNullOrWhiteSpace(device.Name)
        && VersionFormat().IsMatch(device.AppVersion);

    private static string Truncate(string name) => name.Length <= MaxDeviceNameLength ? name : name[..MaxDeviceNameLength];

    [GeneratedRegex("^[0-9]{6}$")]
    private static partial Regex CodeFormat();

    [GeneratedRegex("^p_[a-f0-9]{16}$")]
    private static partial Regex PresentationIdFormat();

    [GeneratedRegex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")]
    private static partial Regex DeviceIdFormat();

    [GeneratedRegex(@"^\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?$")]
    private static partial Regex VersionFormat();
}
