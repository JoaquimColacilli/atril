using System.Globalization;
using System.Text.Json;
using Atril.Core.Protocol;
using Microsoft.AspNetCore.Http;

namespace Atril.Server.Pipeline;

internal static class Problems
{
    private const string ContentType = "application/problem+json";

    public static ProblemResponse BadRequest(int status = StatusCodes.Status400BadRequest) =>
        new(ProblemTypes.BadRequest, "El pedido no es válido", status, "El cuerpo del pedido no cumple el protocolo.");

    public static ProblemResponse InvalidCode() =>
        new(ProblemTypes.InvalidCode, "El código no es válido", StatusCodes.Status401Unauthorized, "Revisá el código que muestra la notebook y probá de nuevo.");

    public static ProblemResponse Unauthorized() =>
        new(ProblemTypes.Unauthorized, "Este dispositivo no está vinculado", StatusCodes.Status401Unauthorized);

    public static ProblemResponse ForbiddenNetwork() =>
        new(ProblemTypes.ForbiddenNetwork, "Solo se aceptan pedidos de la red local", StatusCodes.Status403Forbidden);

    public static ProblemResponse ForbiddenOrigin() =>
        new(ProblemTypes.ForbiddenOrigin, "El pedido viene de otra página", StatusCodes.Status403Forbidden);

    public static ProblemResponse NotFound() =>
        new(ProblemTypes.NotFound, "No existe", StatusCodes.Status404NotFound);

    public static ProblemResponse IncompatibleProtocol() =>
        new(ProblemTypes.IncompatibleProtocol, "La versión del protocolo no es compatible", StatusCodes.Status426UpgradeRequired);

    public static ProblemResponse Internal() =>
        new(ProblemTypes.Internal, "Error interno", StatusCodes.Status500InternalServerError);

    public static ProblemResponse TooManyAttempts(HttpContext context, TimeSpan retryAfter)
    {
        ArgumentNullException.ThrowIfNull(context);
        var seconds = Math.Max(1, (int)Math.Ceiling(retryAfter.TotalSeconds));
        context.Response.Headers.RetryAfter = seconds.ToString(CultureInfo.InvariantCulture);
        return new ProblemResponse(ProblemTypes.TooManyAttempts, "Demasiados intentos", StatusCodes.Status429TooManyRequests, RetryAfterSeconds: seconds);
    }

    public static ProblemResponse ForStatus(int status) => status switch
    {
        StatusCodes.Status401Unauthorized => Unauthorized(),
        StatusCodes.Status403Forbidden => ForbiddenNetwork(),
        StatusCodes.Status404NotFound => NotFound(),
        StatusCodes.Status426UpgradeRequired => IncompatibleProtocol(),
        >= 500 => Internal(),
        _ => BadRequest(status),
    };

    public static IResult Result(ProblemResponse problem)
    {
        ArgumentNullException.ThrowIfNull(problem);
        return TypedResults.Json(problem, AtrilJsonContext.Default.ProblemResponse, ContentType, problem.Status);
    }

    public static async Task WriteAsync(HttpContext context, ProblemResponse problem, CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(context);
        ArgumentNullException.ThrowIfNull(problem);
        context.Response.StatusCode = problem.Status;
        context.Response.ContentType = ContentType;
        await JsonSerializer.SerializeAsync(context.Response.Body, problem, AtrilJsonContext.Default.ProblemResponse, cancellationToken);
    }
}
