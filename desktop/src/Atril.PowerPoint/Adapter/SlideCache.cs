using System.Globalization;

namespace Atril.PowerPoint.Adapter;

internal sealed class SlideCache
{
    private const long MaxBytes = 1L << 30;
    private const string TemporarySuffix = ".tmp.png";

    private readonly string _root;

    public SlideCache(string root)
    {
        ArgumentNullException.ThrowIfNull(root);
        _root = root;
    }

    public string PathFor(string presentationId, int index) =>
        Path.Combine(_root, presentationId, index.ToString(CultureInfo.InvariantCulture) + ".png");

    public bool Exists(string presentationId, int index) => File.Exists(PathFor(presentationId, index));

    public string TemporaryFor(string presentationId, int index)
    {
        var directory = Path.Combine(_root, presentationId);
        Directory.CreateDirectory(directory);
        return Path.Combine(directory, $"{index.ToString(CultureInfo.InvariantCulture)}.{Guid.NewGuid():N}{TemporarySuffix}");
    }

    public void Commit(string temporary, string presentationId, int index) =>
        File.Move(temporary, PathFor(presentationId, index), overwrite: true);

    public static void Discard(string temporary)
    {
        try
        {
            if (File.Exists(temporary))
            {
                File.Delete(temporary);
            }
        }
        catch (IOException)
        {
        }
        catch (UnauthorizedAccessException)
        {
        }
    }

    public void CleanUp(int keepPresentations)
    {
        Directory.CreateDirectory(_root);
        foreach (var temporary in Directory.EnumerateFiles(_root, "*" + TemporarySuffix, SearchOption.AllDirectories))
        {
            Discard(temporary);
        }

        var directories = new DirectoryInfo(_root).GetDirectories()
            .OrderByDescending(directory => directory.LastWriteTimeUtc)
            .ToList();
        long total = 0;
        for (var i = 0; i < directories.Count; i++)
        {
            total += directories[i].EnumerateFiles().Sum(file => file.Length);
            if (i >= keepPresentations || total > MaxBytes)
            {
                try
                {
                    directories[i].Delete(recursive: true);
                }
                catch (IOException)
                {
                }
                catch (UnauthorizedAccessException)
                {
                }
            }
        }
    }
}
