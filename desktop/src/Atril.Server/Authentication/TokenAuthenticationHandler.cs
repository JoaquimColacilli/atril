using System.Security.Claims;
using System.Text.Encodings.Web;
using Atril.Core.Devices;
using Atril.Server.Pipeline;
using Microsoft.AspNetCore.Authentication;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Options;

namespace Atril.Server.Authentication;

internal sealed class TokenAuthenticationHandler(
    IOptionsMonitor<AuthenticationSchemeOptions> options,
    ILoggerFactory logger,
    UrlEncoder encoder,
    IDeviceRegistry devices)
    : AuthenticationHandler<AuthenticationSchemeOptions>(options, logger, encoder)
{
    public const string SchemeName = "AtrilToken";
    public const string DeviceClaim = "atril:device";
    private const string BearerPrefix = "Bearer ";

    protected override Task<AuthenticateResult> HandleAuthenticateAsync()
    {
        string? header = Request.Headers.Authorization;
        if (header is null || !header.StartsWith(BearerPrefix, StringComparison.Ordinal))
        {
            return Task.FromResult(AuthenticateResult.NoResult());
        }

        var device = devices.FindByToken(header[BearerPrefix.Length..].Trim());
        if (device is null)
        {
            return Task.FromResult(AuthenticateResult.Fail("Unknown device token."));
        }

        devices.Touch(device.Id);
        var identity = new ClaimsIdentity([new Claim(DeviceClaim, device.Id)], SchemeName);
        return Task.FromResult(AuthenticateResult.Success(new AuthenticationTicket(new ClaimsPrincipal(identity), SchemeName)));
    }

    protected override Task HandleChallengeAsync(AuthenticationProperties properties) =>
        Problems.WriteAsync(Context, Problems.Unauthorized(), Context.RequestAborted);

    protected override Task HandleForbiddenAsync(AuthenticationProperties properties) =>
        Problems.WriteAsync(Context, Problems.Unauthorized(), Context.RequestAborted);
}
