using Atril.Core.Network;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.Logging;

namespace Atril.Server.Pipeline;

internal sealed class LocalNetworkMiddleware(RequestDelegate next, ILogger<LocalNetworkMiddleware> logger)
{
    public async Task InvokeAsync(HttpContext context)
    {
        var remote = context.Connection.RemoteIpAddress;
        if (remote is null || !LocalNetworkPolicy.IsAllowed(remote))
        {
            ServerLog.RejectedNetwork(logger, remote);
            await Problems.WriteAsync(context, Problems.ForbiddenNetwork(), context.RequestAborted);
            return;
        }

        await next(context);
    }
}
