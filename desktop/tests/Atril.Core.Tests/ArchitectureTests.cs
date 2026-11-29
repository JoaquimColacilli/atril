using System.Globalization;
using System.Reflection;
using System.Runtime.Loader;

namespace Atril.Core.Tests;

public sealed class ArchitectureTests
{
    private static readonly string[] RepoAssemblies =
        ["Atril.Core", "Atril.Server", "Atril.PowerPoint", "Atril.Fakes", "Atril", "Atril.DemoServer"];

    public static TheoryData<string, string, string[]> Rules() => new()
    {
        { "Atril.Core", "src/Atril.Core/bin/{0}/net10.0/Atril.Core.dll", [] },
        { "Atril.Server", "src/Atril.Server/bin/{0}/net10.0/Atril.Server.dll", ["Atril.Core"] },
        { "Atril.PowerPoint", "src/Atril.PowerPoint/bin/{0}/net10.0-windows/Atril.PowerPoint.dll", ["Atril.Core"] },
        { "Atril.Fakes", "src/Atril.Fakes/bin/{0}/net10.0/Atril.Fakes.dll", ["Atril.Core"] },
        { "Atril", "src/Atril.App/bin/{0}/net10.0-windows/Atril.dll", ["Atril.Core", "Atril.Server", "Atril.PowerPoint", "Atril.Fakes"] },
        { "Atril.DemoServer", "tools/Atril.DemoServer/bin/{0}/net10.0/Atril.DemoServer.dll", ["Atril.Core", "Atril.Server", "Atril.Fakes"] },
    };

    [Theory]
    [MemberData(nameof(Rules))]
    public void ReferencesOnlyAllowedProjects(string assembly, string relativePath, string[] allowed)
    {
        var path = Path.GetFullPath(Path.Combine(Metadata("DesktopRoot"), string.Format(CultureInfo.InvariantCulture, relativePath, Metadata("Configuration"))));
        File.Exists(path).ShouldBeTrue($"Missing {path}: build the whole solution before running the tests.");

        var context = new AssemblyLoadContext(assembly, isCollectible: true);
        try
        {
            var references = context.LoadFromAssemblyPath(path)
                .GetReferencedAssemblies()
                .Select(reference => reference.Name!)
                .Where(name => RepoAssemblies.Contains(name))
                .ToArray();

            references.ShouldBeSubsetOf(allowed);
        }
        finally
        {
            context.Unload();
        }
    }

    private static string Metadata(string key) =>
        typeof(ArchitectureTests).Assembly
            .GetCustomAttributes<AssemblyMetadataAttribute>()
            .Single(attribute => attribute.Key == key)
            .Value!;
}
