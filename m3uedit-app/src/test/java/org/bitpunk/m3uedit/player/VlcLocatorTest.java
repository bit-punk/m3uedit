package org.bitpunk.m3uedit.player;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class VlcLocatorTest {
    private static final String PROGRAM_FILES = "C:\\Program Files";
    private static final String PROGRAM_FILES_X86 = "C:\\Program Files (x86)";
    private static final Path WINDOWS_VLC = windowsVlc(PROGRAM_FILES);
    private static final Path WINDOWS_VLC_X86 = windowsVlc(PROGRAM_FILES_X86);
    private static final Path MAC_VLC = Path.of("/Applications/VLC.app/Contents/MacOS/VLC");

    @Test
    void testVlcInstalledInProgramFilesIsUsedOnWindows() {
        VlcLocator locator = windows("C:\\Windows\\system32;C:\\Windows", Set.of(WINDOWS_VLC));
        assertThat(locator.resolve("vlc")).isEqualTo(WINDOWS_VLC.toString());
    }

    @Test
    void test32BitVlcIsUsedOnWindows() {
        VlcLocator locator = windows("C:\\Windows", Set.of(WINDOWS_VLC_X86));
        assertThat(locator.resolve("vlc")).isEqualTo(WINDOWS_VLC_X86.toString());
    }

    @Test
    void testVlcOnThePathIsKeptOnWindows() {
        String vlcDir = "D:\\Tools\\VLC";
        VlcLocator locator = windows("C:\\Windows;\"" + vlcDir + "\"", Set.of(Path.of(vlcDir, "vlc.exe"), WINDOWS_VLC));
        assertThat(locator.resolve("vlc")).isEqualTo("vlc");
    }

    @Test
    void testCommandIsKeptIfVlcIsNotInstalledOnWindows() {
        VlcLocator locator = windows("C:\\Windows", Set.of());
        assertThat(locator.resolve("vlc")).isEqualTo("vlc");
    }

    @Test
    void testOtherPlayersAreNotChanged() {
        VlcLocator locator = windows("C:\\Windows", Set.of(WINDOWS_VLC));
        assertThat(locator.resolve("mpv")).isEqualTo("mpv");
        assertThat(locator.resolve("D:\\VLC\\vlc.exe")).isEqualTo("D:\\VLC\\vlc.exe");
    }

    @Test
    void testVlcApplicationIsUsedOnMac() {
        VlcLocator locator = new VlcLocator("Mac OS X", Map.of("PATH", "/usr/bin:/bin")::get, Set.of(MAC_VLC)::contains);
        assertThat(locator.resolve("vlc")).isEqualTo(MAC_VLC.toString());
    }

    @Test
    void testCommandIsKeptOnLinux() {
        VlcLocator locator = new VlcLocator("Linux", Map.of("PATH", "/usr/bin")::get, Set.of(MAC_VLC)::contains);
        assertThat(locator.resolve("vlc")).isEqualTo("vlc");
    }

    private static VlcLocator windows(String path, Set<Path> existingFiles) {
        Map<String, String> environment = Map.of("PATH", path, "ProgramFiles", PROGRAM_FILES,
                "ProgramFiles(x86)", PROGRAM_FILES_X86);
        return new VlcLocator("Windows 11", environment::get, existingFiles::contains);
    }

    private static Path windowsVlc(String programFiles) {
        return Path.of(programFiles, Path.of("VideoLAN", "VLC", "vlc.exe").toString());
    }
}
