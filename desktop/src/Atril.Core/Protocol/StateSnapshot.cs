using System.Text.Json.Serialization;

namespace Atril.Core.Protocol;

public sealed record StateSnapshot(
    int Protocol,
    long Revision,
    DateTimeOffset HostTime,
    HostInfo Host,
    PowerPointStatus PowerPoint,
    PresentationInfo? Presentation,
    ShowState? Show);

[JsonConverter(typeof(JsonStringEnumConverter<PowerPointStatus>))]
public enum PowerPointStatus
{
    [JsonStringEnumMemberName("notRunning")]
    NotRunning,

    [JsonStringEnumMemberName("connected")]
    Connected,

    [JsonStringEnumMemberName("busy")]
    Busy,
}

public sealed record PresentationInfo(string Id, string Title, int SlideCount, double AspectRatio, int ImagesReady);

public sealed record ShowState(
    ShowStatus Status,
    DateTimeOffset StartedAt,
    int? Position,
    int Total,
    bool Loop,
    CurrentSlide Current,
    NextSlide? Next);

[JsonConverter(typeof(JsonStringEnumConverter<ShowStatus>))]
public enum ShowStatus
{
    [JsonStringEnumMemberName("running")]
    Running,

    [JsonStringEnumMemberName("paused")]
    Paused,

    [JsonStringEnumMemberName("black")]
    Black,

    [JsonStringEnumMemberName("white")]
    White,

    [JsonStringEnumMemberName("ended")]
    Ended,
}

public sealed record CurrentSlide(int Index, string? Image, string Notes, bool Hidden, ClickProgress? Clicks, string? Screen = null);

public sealed record NextSlide(int Index, string? Image, string Notes);

public sealed record ClickProgress(int Done, int Total);
