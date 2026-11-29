using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.Logging;

namespace Atril.Server.Pipeline;

internal sealed class ErrorMiddleware(RequestDelegate next, ILogger<ErrorMiddleware> logger)
{
    public async Task InvokeAsync(HttpContext context)
    {
        try
        {
            await next(context);
        }
        catch (BadHttpRequestException exception) when (!context.Response.HasStarted)
        {
            await Problems.WriteAsync(context, Problems.BadRequest(exception.StatusCode), context.RequestAborted);
            return;
        }
        catch (OperationCanceledException) when (context.RequestAborted.IsCancellationRequested)
        {
            return;
        }
        catch (Exception exception) when (!context.Response.HasStarted)
        {
            ServerLog.UnhandledError(logger, context.Request.Path, exception);
            await Problems.WriteAsync(context, Problems.Internal(), context.RequestAborted);
            return;
        }

        if (!context.Response.HasStarted && context.Response.StatusCode >= StatusCodes.Status400BadRequest)
        {
            await Problems.WriteAsync(context, Problems.ForStatus(context.Response.StatusCode), context.RequestAborted);
        }
    }
}
