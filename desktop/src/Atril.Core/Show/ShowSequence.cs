namespace Atril.Core.Show;

public sealed record SlideMeta(int Index, int SlideId, bool Hidden);

public enum ShowRange
{
    All,
    Range,
    Custom,
}

public sealed record ShowSettings(ShowRange Range, int StartingSlide, int EndingSlide, IReadOnlyList<int>? CustomSlideIds, bool Loop);

public readonly record struct ShowPoint(int? Position, int? NextIndex);

public sealed class ShowSequence
{
    private readonly IReadOnlyList<SlideMeta> _order;
    private readonly List<int> _visible;
    private readonly bool _loop;

    private ShowSequence(IReadOnlyList<SlideMeta> order, bool loop)
    {
        _order = order;
        _visible = order.Where(slide => !slide.Hidden).Select(slide => slide.Index).ToList();
        _loop = loop;
    }

    public int Total => _visible.Count;

    public static ShowSequence Create(IReadOnlyList<SlideMeta> slides, ShowSettings settings)
    {
        ArgumentNullException.ThrowIfNull(slides);
        ArgumentNullException.ThrowIfNull(settings);

        IReadOnlyList<SlideMeta> order = settings.Range switch
        {
            ShowRange.Range => slides.Where(slide => slide.Index >= settings.StartingSlide && slide.Index <= settings.EndingSlide).ToArray(),
            ShowRange.Custom => (settings.CustomSlideIds ?? [])
                .Select(id => slides.FirstOrDefault(slide => slide.SlideId == id))
                .OfType<SlideMeta>()
                .ToArray(),
            _ => slides,
        };

        return new ShowSequence(order, settings.Loop);
    }

    public ShowPoint Locate(int currentIndex)
    {
        var visiblePosition = _visible.IndexOf(currentIndex);
        int? position = visiblePosition >= 0 ? visiblePosition + 1 : null;
        return new ShowPoint(position, NextAfter(currentIndex));
    }

    private int? NextAfter(int currentIndex)
    {
        var orderPosition = PositionInOrder(currentIndex);
        var following = orderPosition >= 0
            ? _order.Skip(orderPosition + 1)
            : _order.Where(slide => slide.Index > currentIndex);

        var next = following.FirstOrDefault(slide => !slide.Hidden);
        if (next is not null)
        {
            return next.Index;
        }

        if (!_loop || _visible.Count == 0)
        {
            return null;
        }

        var first = _visible[0];
        return first == currentIndex ? null : first;
    }

    private int PositionInOrder(int currentIndex)
    {
        for (var i = 0; i < _order.Count; i++)
        {
            if (_order[i].Index == currentIndex)
            {
                return i;
            }
        }

        return -1;
    }
}
