using Atril.Core.Protocol;
using Atril.Core.Show;

namespace Atril.PowerPoint.Adapter;

internal enum ComFailure
{
    Detached,
    Busy,
    MissingMember,
    Transient,
}

internal static class ComErrors
{
    public const int CallRejected = unchecked((int)0x80010001);
    public const int RetryLater = unchecked((int)0x8001010A);
    public const int Disconnected = unchecked((int)0x80010108);
    public const int ServerDied = unchecked((int)0x80010007);
    public const int ServerDiedDne = unchecked((int)0x80010012);
    public const int ObjectNotConnected = unchecked((int)0x800401FD);
    public const int ServerUnavailable = unchecked((int)0x800706BA);
    public const int CallFailed = unchecked((int)0x800706BE);
    public const int UnknownName = unchecked((int)0x80020006);
    public const int MemberNotFound = unchecked((int)0x80020003);

    public static ComFailure Classify(int hresult) => hresult switch
    {
        Disconnected or ServerDied or ServerDiedDne or ObjectNotConnected or ServerUnavailable or CallFailed => ComFailure.Detached,
        CallRejected or RetryLater => ComFailure.Busy,
        UnknownName or MemberNotFound => ComFailure.MissingMember,
        _ => ComFailure.Transient,
    };
}

internal static class ClickIndex
{
    private const int AfterAllAnimations = -2;

    public static ClickProgress Normalize(int index, int count)
    {
        var total = Math.Max(0, count);
        var done = index switch
        {
            AfterAllAnimations => total,
            < 0 => 0,
            _ => Math.Min(index, total),
        };
        return new ClickProgress(done, total);
    }
}

internal static class NotesText
{
    public static string Normalize(string raw)
    {
        ArgumentNullException.ThrowIfNull(raw);
        return raw
            .Replace("\r\n", "\n", StringComparison.Ordinal)
            .Replace('\r', '\n')
            .Replace('\v', '\n')
            .TrimEnd();
    }
}

internal static class PowerPointMaps
{
    public static ShowStatus Status(int viewState) => viewState switch
    {
        2 => ShowStatus.Paused,
        3 => ShowStatus.Black,
        4 => ShowStatus.White,
        5 => ShowStatus.Ended,
        _ => ShowStatus.Running,
    };

    public static ShowRange Range(int rangeType) => rangeType switch
    {
        2 => ShowRange.Range,
        3 => ShowRange.Custom,
        _ => ShowRange.All,
    };
}

internal static class BusyRetryPolicy
{
    private const int RetryEveryMilliseconds = 150;
    private const int GiveUpAfterMilliseconds = 10_000;

    public static int Delay(int elapsedMilliseconds) =>
        elapsedMilliseconds < GiveUpAfterMilliseconds ? RetryEveryMilliseconds : -1;
}

internal sealed record SlideModel(SlideMeta Meta, string Notes);

internal sealed record PresentationModel(string Id, string Title, IReadOnlyList<SlideModel> Slides, double AspectRatio, ShowSettings Settings)
{
    public SlideModel? Slide(int index) => Slides.FirstOrDefault(slide => slide.Meta.Index == index);
}

internal sealed record ShowReading(ShowStatus Status, int CurrentIndex, ClickProgress? Clicks, DateTimeOffset StartedAt);

internal static class SnapshotBuilder
{
    public static ShowState Show(PresentationModel presentation, ShowReading reading, Func<int, string?> imagePath)
    {
        ArgumentNullException.ThrowIfNull(presentation);
        ArgumentNullException.ThrowIfNull(reading);
        ArgumentNullException.ThrowIfNull(imagePath);

        var sequence = ShowSequence.Create(presentation.Slides.Select(slide => slide.Meta).ToArray(), presentation.Settings);
        var point = sequence.Locate(reading.CurrentIndex);
        var current = presentation.Slide(reading.CurrentIndex);
        var next = point.NextIndex is { } nextIndex ? presentation.Slide(nextIndex) : null;

        return new ShowState(
            reading.Status,
            reading.StartedAt,
            point.Position,
            sequence.Total,
            presentation.Settings.Loop,
            new CurrentSlide(reading.CurrentIndex, imagePath(reading.CurrentIndex), current?.Notes ?? string.Empty, current?.Meta.Hidden ?? false, reading.Clicks),
            next is null ? null : new NextSlide(next.Meta.Index, imagePath(next.Meta.Index), next.Notes));
    }
}

internal sealed record ExportContext(
    IReadOnlyCollection<int> Missing,
    IReadOnlyList<int> ShowOrder,
    IReadOnlyCollection<int> Hidden,
    bool ShowOpen,
    int? Current,
    int? Next,
    TimeSpan SinceChange,
    TimeSpan? LastExportDuration,
    IReadOnlyDictionary<int, int> Failures,
    IReadOnlyList<int>? Requested = null);

internal static class ExportPlanner
{
    public const int MaxFailures = 3;
    public static readonly TimeSpan QuietAfterChange = TimeSpan.FromMilliseconds(700);
    public static readonly TimeSpan FastEnoughDuringShow = TimeSpan.FromMilliseconds(250);

    public static int? Next(ExportContext context)
    {
        ArgumentNullException.ThrowIfNull(context);
        if (context.ShowOpen)
        {
            if (context.SinceChange <= QuietAfterChange
                || context.LastExportDuration is not { } last
                || last >= FastEnoughDuringShow)
            {
                return null;
            }

            return new[] { context.Current, context.Next }
                .OfType<int>()
                .FirstOrDefault(index => IsPending(context, index)) is var urgent and > 0 ? urgent : null;
        }

        var ordered = (context.Requested ?? []).Concat(context.ShowOrder.Where(index => !context.Hidden.Contains(index)))
            .Concat(context.ShowOrder.Where(context.Hidden.Contains))
            .Concat(context.Missing.Where(index => !context.ShowOrder.Contains(index)).Order());

        return ordered.FirstOrDefault(index => IsPending(context, index)) is var candidate and > 0 ? candidate : null;
    }

    private static bool IsPending(ExportContext context, int index) =>
        context.Missing.Contains(index)
        && (!context.Failures.TryGetValue(index, out var failures) || failures < MaxFailures);
}
