using Microsoft.AspNetCore.StaticFiles;
using Microsoft.Extensions.FileProviders;

namespace Atril.Server.Web;

internal static class WebAssets
{
    private const string Root = "wwwroot";

    public static IFileProvider Embedded()
    {
        try
        {
            return new ManifestEmbeddedFileProvider(typeof(WebAssets).Assembly, Root);
        }
        catch (InvalidOperationException)
        {
            return new NullFileProvider();
        }
        catch (DirectoryNotFoundException)
        {
            return new NullFileProvider();
        }
    }

    public static void SetCacheHeaders(StaticFileResponseContext context)
    {
        ArgumentNullException.ThrowIfNull(context);
        var hashed = context.Context.Request.Path.StartsWithSegments("/assets", StringComparison.Ordinal);
        var headers = context.Context.Response.Headers;
        headers.CacheControl = hashed ? "public, max-age=31536000, immutable" : "no-cache";
        headers.XContentTypeOptions = "nosniff";
        headers.XFrameOptions = "DENY";
    }
}
