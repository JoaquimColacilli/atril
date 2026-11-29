namespace Atril.Core.Presentation;

public interface IPresentationSource
{
    string? FindSlideImage(string presentationId, int index);

    void Prioritize(string presentationId, int index);
}
