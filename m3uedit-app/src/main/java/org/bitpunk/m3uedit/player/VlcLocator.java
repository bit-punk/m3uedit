package org.bitpunk.m3uedit.player;

import org.apache.commons.lang3.StringUtils;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Finds the installed VLC if the player is configured as {@code vlc} but cannot be found via the PATH. The installer
 * of VLC for Windows does not add it to the PATH, and on macOS it is only an application bundle, so {@code vlc} alone
 * cannot be started there.
 */
class VlcLocator {
    private static final String VLC = "vlc";
    private static final String[] WINDOWS_PROGRAM_DIRS = {"ProgramFiles", "ProgramW6432", "ProgramFiles(x86)"};
    private static final Path WINDOWS_VLC = Path.of("VideoLAN", "VLC", "vlc.exe");
    private static final Path MAC_VLC = Path.of("/Applications/VLC.app/Contents/MacOS/VLC");

    private final boolean windows;
    private final boolean mac;
    private final Function<String, String> environment;
    private final Predicate<Path> isFile;

    VlcLocator() {
        this(System.getProperty("os.name", ""), System::getenv, Files::isRegularFile);
    }

    VlcLocator(String osName, Function<String, String> environment, Predicate<Path> isFile) {
        String os = osName.toLowerCase(Locale.ROOT);
        this.windows = os.startsWith("windows");
        this.mac = os.startsWith("mac");
        this.environment = environment;
        this.isFile = isFile;
    }

    /**
     * @return the path of the installed VLC if the command is {@code vlc} and it is not found via the PATH, otherwise
     * the command as it is
     */
    String resolve(String command) {
        if (!VLC.equalsIgnoreCase(command) || isOnPath(command)) {
            return command;
        }
        return installedVlc().map(Path::toString).orElse(command);
    }

    private boolean isOnPath(String command) {
        String path = environment.apply("PATH");
        if (StringUtils.isBlank(path)) {
            return false;
        }
        String executable = windows ? command + ".exe" : command;
        for (String dir : path.split(windows ? ";" : ":")) {
            Optional<Path> candidate = path(StringUtils.strip(dir, " \""), executable);
            if (candidate.isPresent() && isFile.test(candidate.get())) {
                return true;
            }
        }
        return false;
    }

    private Optional<Path> installedVlc() {
        List<Path> candidates = new ArrayList<>();
        if (windows) {
            for (String programDir : WINDOWS_PROGRAM_DIRS) {
                String dir = environment.apply(programDir);
                if (StringUtils.isNotBlank(dir)) {
                    path(dir, WINDOWS_VLC.toString()).ifPresent(candidates::add);
                }
            }
        } else if (mac) {
            candidates.add(MAC_VLC);
        }
        return candidates.stream().filter(isFile).findFirst();
    }

    private static Optional<Path> path(String dir, String file) {
        try {
            return StringUtils.isBlank(dir) ? Optional.empty() : Optional.of(Path.of(dir, file));
        } catch (InvalidPathException e) {
            // an entry of the PATH that is no valid path is ignored
            return Optional.empty();
        }
    }
}
