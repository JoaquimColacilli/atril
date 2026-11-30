using Microsoft.Extensions.Logging;

namespace Atril.Server;

internal static partial class ServerLog
{
    [LoggerMessage(EventId = 100, Level = LogLevel.Warning, Message = "Rejected request from non-local address {RemoteAddress}")]
    public static partial void RejectedNetwork(ILogger logger, System.Net.IPAddress? remoteAddress);

    [LoggerMessage(EventId = 109, Level = LogLevel.Warning, Message = "Rejected request with foreign origin {Origin}")]
    public static partial void RejectedOrigin(ILogger logger, string origin);

    [LoggerMessage(EventId = 101, Level = LogLevel.Information, Message = "Paired device {DeviceId} ({DeviceName}) from {RemoteAddress}")]
    public static partial void Paired(ILogger logger, string deviceId, string deviceName, System.Net.IPAddress remoteAddress);

    [LoggerMessage(EventId = 102, Level = LogLevel.Warning, Message = "Pairing attempt with a wrong or expired code from {RemoteAddress}")]
    public static partial void PairingFailed(ILogger logger, System.Net.IPAddress remoteAddress);

    [LoggerMessage(EventId = 103, Level = LogLevel.Warning, Message = "Pairing blocked for {RemoteAddress} during {RetryAfterSeconds} s")]
    public static partial void PairingBlocked(ILogger logger, System.Net.IPAddress remoteAddress, int retryAfterSeconds);

    [LoggerMessage(EventId = 104, Level = LogLevel.Information, Message = "Device {DeviceId} unpaired itself")]
    public static partial void Unpaired(ILogger logger, string deviceId);

    [LoggerMessage(EventId = 105, Level = LogLevel.Information, Message = "Event stream opened for device {DeviceId}")]
    public static partial void StreamOpened(ILogger logger, string deviceId);

    [LoggerMessage(EventId = 106, Level = LogLevel.Information, Message = "Slide image {PresentationId}/{Index} not ready; priority requested")]
    public static partial void ImageMissing(ILogger logger, string presentationId, int index);

    [LoggerMessage(EventId = 107, Level = LogLevel.Error, Message = "Unhandled error on {Path}")]
    public static partial void UnhandledError(ILogger logger, string path, Exception exception);

    [LoggerMessage(EventId = 108, Level = LogLevel.Warning, Message = "Rejected client with protocol {ClientProtocol}")]
    public static partial void IncompatibleClient(ILogger logger, string clientProtocol);
}
