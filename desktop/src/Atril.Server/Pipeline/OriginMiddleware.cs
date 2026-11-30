using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.Logging;

namespace Atril.Server.Pipeline;

internal sealed class OriginMiddleware(RequestDelegate next, ILogger<OriginMiddleware> logger)
{
    public async Task InvokeAsync(HttpContext context)
    {
        var method = context.Request.Method;
        string? origin = context.Request.Headers.Origin;
        if ((HttpMethods.IsPost(method) || HttpMethods.IsDelete(method)) && origin is not null && !IsSameHost(origin, context.Request.Host))
        {
            ServerLog.RejectedOrigin(logger, origin);
            await Problems.WriteAsync(context, Problems.ForbiddenOrigin(), context.RequestAborted);
            return;
        }

        await next(context);
    }

    internal static bool IsSameHost(string origin, HostString host) =>
        Uri.TryCreate(origin, UriKind.Absolute, out var uri)
        && (uri.Scheme == Uri.UriSchemeHttp || uri.Scheme == Uri.UriSchemeHttps)
        && string.Equals(uri.Authority, host.Value, StringComparison.OrdinalIgnoreCase);
}
