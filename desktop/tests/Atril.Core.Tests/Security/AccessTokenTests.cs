using System.Text.RegularExpressions;
using Atril.Core.Security;

namespace Atril.Core.Tests.Security;

public sealed partial class AccessTokenTests
{
    [Fact]
    public void TokenHasPrefixAndFortyThreeBase64UrlCharacters()
    {
        TokenFormat().IsMatch(AccessToken.Create()).ShouldBeTrue();
    }

    [Fact]
    public void TokensAreRandom()
    {
        AccessToken.Create().ShouldNotBe(AccessToken.Create());
    }

    [Fact]
    public void HashIsStableHex()
    {
        var token = AccessToken.Create();

        AccessToken.Hash(token).ShouldBe(AccessToken.Hash(token));
        HexSha256().IsMatch(AccessToken.Hash(token)).ShouldBeTrue();
    }

    [Fact]
    public void MatchesOnlyTheTokenThatProducedTheHash()
    {
        var token = AccessToken.Create();
        var hash = AccessToken.Hash(token);

        AccessToken.Matches(token, hash).ShouldBeTrue();
        AccessToken.Matches(AccessToken.Create(), hash).ShouldBeFalse();
    }

    [Theory]
    [InlineData("")]
    [InlineData("atk_")]
    [InlineData("atk_short")]
    [InlineData("xyz_Zm9vYmFyYmF6cXV4cXV1eHF1dXhxdXV4cXV1eHF1dXg")]
    [InlineData("atk_Zm9vYmFyYmF6cXV4cXV1eHF1dXhxdXV4cXV1eHF1dX!")]
    public void MalformedTokensAreRejected(string token)
    {
        AccessToken.IsWellFormed(token).ShouldBeFalse();
    }

    [Fact]
    public void FixtureTokenIsWellFormed()
    {
        AccessToken.IsWellFormed("atk_Zm9vYmFyYmF6cXV4cXV1eHF1dXhxdXV4cXV1eHF1dXg").ShouldBeTrue();
    }

    [GeneratedRegex("^atk_[A-Za-z0-9_-]{43}$")]
    private static partial Regex TokenFormat();

    [GeneratedRegex("^[0-9a-f]{64}$")]
    private static partial Regex HexSha256();
}
