package dev.hub.app.github

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The saved GitHub token is a secret. These tests pin the rule that it is only ever attached to
 * requests for GitHub's own hosts: release APK downloads now use the token too (private
 * repositories), so the guard has to cover every request path.
 */
class GitHubTokenScopeTest {

    @Test
    fun `github hosts receive the token`() {
        assertTrue(isGitHubEndpoint("https://github.com/owner/repo/releases/download/v1/plugin.apk"))
        assertTrue(isGitHubEndpoint("https://api.github.com/repos/owner/repo/releases/latest"))
        assertTrue(isGitHubEndpoint("https://objects.github.com/asset"))
        assertTrue("host names are case insensitive", isGitHubEndpoint("https://GitHub.com/owner/repo"))
    }

    @Test
    fun `look-alike and non-github hosts are refused`() {
        assertFalse(isGitHubEndpoint("https://github.com.evil.example/plugin.apk"))
        assertFalse(isGitHubEndpoint("https://notgithub.com/plugin.apk"))
        assertFalse(isGitHubEndpoint("https://evilgithub.com/plugin.apk"))
        assertFalse(isGitHubEndpoint("http://github.com/owner/repo"))
        assertFalse(isGitHubEndpoint("not a url"))
        assertFalse(isGitHubEndpoint(""))
    }

    @Test
    fun `file hosts stay anonymous`() {
        assertFalse(isGitHubEndpoint("https://raw.githubusercontent.com/owner/repo/main/store/store.json"))
        assertFalse(isGitHubEndpoint("https://objects.githubusercontent.com/asset"))
    }
}
