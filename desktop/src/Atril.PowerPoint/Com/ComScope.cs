using System.Runtime.InteropServices;

namespace Atril.PowerPoint.Com;

internal sealed class ComScope : IDisposable
{
    private readonly Stack<object> _objects = new();

    public T Track<T>(T value)
        where T : class
    {
        if (value is not null && Marshal.IsComObject(value))
        {
            _objects.Push(value);
        }

        return value!;
    }

    public void Dispose()
    {
        while (_objects.Count > 0)
        {
            Release(_objects.Pop());
        }
    }

    public static void Release(object? value)
    {
        if (value is null || !Marshal.IsComObject(value))
        {
            return;
        }

        try
        {
            Marshal.ReleaseComObject(value);
        }
        catch (InvalidComObjectException)
        {
        }
    }
}
