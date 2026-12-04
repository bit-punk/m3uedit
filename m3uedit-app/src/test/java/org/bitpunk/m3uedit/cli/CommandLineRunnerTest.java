package org.bitpunk.m3uedit.cli;

import javafx.stage.Window;
import org.bitpunk.m3uedit.api.*;
import org.bitpunk.m3uedit.model.DataModel;
import org.bitpunk.m3uedit.plugins.PluginStates;
import org.bitpunk.m3uedit.util.HeadlessMode;
import org.bitpunk.m3uedit.util.ProjectPersisterUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

class CommandLineRunnerTest {
    @TempDir
    Path dir;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();
    private Path playlist;
    private Path output;

    @BeforeEach
    void setUp() throws Exception {
        playlist = dir.resolve("in.m3u");
        Files.copy(Path.of(Objects.requireNonNull(getClass().getClassLoader().getResource("tvhd.m3u")).toURI()), playlist);
        output = dir.resolve("out.m3u");
    }

    @AfterEach
    void leaveHeadlessMode() {
        HeadlessMode.setActive(false);
    }

    private Path project(String name, Path... inputs) throws Exception {
        StringBuilder yaml = new StringBuilder("---\nname: %s\ninputs:\n".formatted(name));
        for (Path input : inputs) {
            yaml.append("  - type: FileInput\n    source: \"%s\"\n".formatted(input));
        }
        yaml.append("outputs:\n  - type: FileOutput\n    output: %s\n".formatted(output.toUri()));
        return Files.writeString(dir.resolve(name + ".m3uproj"), yaml);
    }

    private int run(CommandLineRunner runner, String... args) throws Exception {
        return runner.run(CommandLineOptions.parse(args));
    }

    private int run(String... args) throws Exception {
        return run(runner(ProjectPersisterUtil::readProject), args);
    }

    private CommandLineRunner runner(CommandLineRunner.ProjectLoader loader) {
        return new CommandLineRunner(new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), loader);
    }

    private String out() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return err.toString(StandardCharsets.UTF_8);
    }

    private static long entries(Path playlist) throws Exception {
        return Files.readAllLines(playlist).stream().filter(line -> line.startsWith("#EXTINF")).count();
    }

    @Test
    void testTheInputsAreReadAndThePlaylistIsWritten() throws Exception {
        int exitCode = run("--run", project("demo", playlist).toString());

        assertThat(exitCode).isEqualTo(CommandLineRunner.OK);
        assertThat(entries(output)).isEqualTo(entries(playlist)).isPositive();
        assertThat(out()).contains("demo", "30 entries read, 30 written to 1 output(s)");
        assertThat(err()).isEmpty();
        assertThat(HeadlessMode.isActive()).as("no dialogs are shown").isTrue();
    }

    @Test
    void testADryRunWritesNothing() throws Exception {
        assertThat(run("-n", "-r", project("demo", playlist).toString())).isEqualTo(CommandLineRunner.OK);

        assertThat(output).doesNotExist();
        assertThat(out()).contains("not written (dry run)");
    }

    @Test
    void testQuietPrintsNothingOnSuccess() throws Exception {
        assertThat(run("-q", "-r", project("demo", playlist).toString())).isEqualTo(CommandLineRunner.OK);

        assertThat(out()).isEmpty();
        assertThat(output).exists();
    }

    @Test
    void testAnInputThatCannotBeReadKeepsThePlaylistWritten() throws Exception {
        Files.writeString(output, "the last good playlist");

        int exitCode = run("-r", project("broken", playlist, dir.resolve("missing.m3u")).toString());

        assertThat(exitCode).isEqualTo(CommandLineRunner.FAILED);
        assertThat(output).hasContent("the last good playlist");
        assertThat(err()).contains("input could not be read", "missing.m3u", "not written, 1 input(s) could not be read");
        // the kind of the error is named, the file alone would not tell what is wrong with it
        assertThat(err()).contains("FileNotFoundException: ");
    }

    @Test
    void testInputErrorsCanBeIgnored() throws Exception {
        int exitCode = run("--ignore-input-errors", "-r", project("broken", playlist, dir.resolve("missing.m3u")).toString());

        assertThat(exitCode).isEqualTo(CommandLineRunner.OK);
        assertThat(entries(output)).isEqualTo(entries(playlist));
        // the error is still reported
        assertThat(err()).contains("input could not be read");
    }

    @Test
    void testNothingIsWrittenWithoutEntries() throws Exception {
        assertThat(run("--ignore-input-errors", "-r", project("none", dir.resolve("missing.m3u")).toString()))
                .isEqualTo(CommandLineRunner.FAILED);
        assertThat(err()).contains("no entries have been read");
        assertThat(output).doesNotExist();
    }

    @Test
    void testAnEmptyPlaylistIsNotWritten() throws Exception {
        Path project = project("filtered", playlist);
        CommandLineRunner runner = runner(file -> {
            DataModel model = ProjectPersisterUtil.loadProject(file);
            model.getFilters().add(new RemoveAllFilter());
            return model;
        });

        assertThat(run(runner, "-r", project.toString())).isEqualTo(CommandLineRunner.FAILED);
        assertThat(err()).contains("the playlist is empty after 30 entries have been read");
        assertThat(output).doesNotExist();
    }

    private static Entry manualEntry() {
        Entry entry = new Entry();
        entry.setName("My Stream");
        entry.setChannelUri("http://example.com/my-stream");
        return entry;
    }

    @Test
    void testAPlaylistCreatedByHandIsWritten() throws Exception {
        Path project = project("manual");
        CommandLineRunner runner = runner(file -> {
            DataModel model = ProjectPersisterUtil.loadProject(file);
            model.addEntry(manualEntry());
            return model;
        });

        assertThat(run(runner, "-r", project.toString())).isEqualTo(CommandLineRunner.OK);
        assertThat(entries(output)).isEqualTo(1);
        assertThat(Files.readString(output)).contains("My Stream", "http://example.com/my-stream");
        assertThat(out()).contains("0 entries read, 1 written to 1 output(s)");
    }

    @Test
    void testEntriesAddedByHandDoNotReplaceTheEntriesOfInputs() throws Exception {
        Files.writeString(output, "the last good playlist");
        Path empty = Files.writeString(dir.resolve("empty.m3u"), "#EXTM3U\n");
        Path project = project("emptyinput", empty);
        CommandLineRunner runner = runner(file -> {
            DataModel model = ProjectPersisterUtil.loadProject(file);
            model.addEntry(manualEntry());
            return model;
        });

        assertThat(run(runner, "-r", project.toString())).isEqualTo(CommandLineRunner.FAILED);
        assertThat(output).hasContent("the last good playlist");
        assertThat(err()).contains("no entries have been read from the inputs");
    }

    @Test
    void testAnEmptyPlaylistWithoutInputsIsNotWritten() throws Exception {
        assertThat(run("-r", project("nothing").toString())).isEqualTo(CommandLineRunner.FAILED);
        assertThat(err()).contains("not written, the playlist is empty").doesNotContain("after");
        assertThat(output).doesNotExist();
    }

    @Test
    void testAnInputReadOnlyPartlyKeepsThePlaylistWritten() throws Exception {
        Files.writeString(output, "the last good playlist");
        Path project = project("partly", playlist);
        CommandLineRunner runner = runner(file -> {
            DataModel model = ProjectPersisterUtil.loadProject(file);
            // e.g. a FritzBox whose HD streams cannot be read, the SD streams can
            model.getInputs().add(new PartlyReadInput());
            return model;
        });

        assertThat(run(runner, "-r", project.toString())).isEqualTo(CommandLineRunner.FAILED);
        assertThat(output).hasContent("the last good playlist");
        assertThat(err()).contains("input could not be read", "tvhd.m3u: status-code 404");

        // the entries read are written if errors are ignored
        assertThat(run(runner, "--ignore-input-errors", "-r", project.toString())).isEqualTo(CommandLineRunner.OK);
        assertThat(entries(output)).isEqualTo(entries(playlist) + 1);
    }

    /**
     * Reads one entry, but reports that another part could not be read.
     */
    private static class PartlyReadInput implements Input {
        {
            PluginStates.enabled(this).set(true);
        }

        @Override
        public Playlist read() {
            Entry entry = new Entry();
            entry.setName("SD Channel");
            entry.setChannelUri("http://example.com/sd");
            throw new InputReadException("tvhd.m3u: status-code 404", List.of(entry));
        }

        @Override
        public String getSource() {
            return "fritz.box";
        }

        @Override
        public boolean configure(Window owner) {
            // nothing to configure
            return true;
        }

        @Override
        public String getName() {
            return "Partly Read Input";
        }

        @Override
        public String getDescription() {
            return "reads a part only";
        }
    }

    @Test
    void testAllProjectsAreRunTheWorstExitCodeIsReturned() throws Exception {
        int exitCode = run("-r", dir.resolve("missing.m3uproj").toString(), "-r", project("demo", playlist).toString());

        assertThat(exitCode).isEqualTo(CommandLineRunner.USAGE);
        assertThat(err()).contains("missing.m3uproj: project-file not found");
        assertThat(output).exists();
    }

    @Test
    void testAProjectThatCannotBeLoaded() throws Exception {
        // an input listed as output (a plugin that is not installed would be opened, see the next test)
        Path broken = Files.writeString(dir.resolve("broken.m3uproj"), "---\nname: broken\noutputs:\n  - type: FileInput\n");

        assertThat(run("-r", broken.toString())).isEqualTo(CommandLineRunner.USAGE);
        // the reason, without --verbose and in one line
        assertThat(err()).contains("broken.m3uproj: project-file could not be loaded: ",
                "FileInput is not a plugin of the kind Output", "line: ").doesNotContain("see the log");
        assertThat(err().lines()).hasSize(1);
    }

    @Test
    void testTheReasonOfAnInvalidProjectFileIsPrintedAlsoWhenQuiet() throws Exception {
        Path invalid = Files.writeString(dir.resolve("invalid.m3uproj"), "---\nname: [unclosed\n");

        assertThat(run("-q", "-r", invalid.toString())).isEqualTo(CommandLineRunner.USAGE);
        assertThat(err()).startsWith(invalid + ": project-file could not be loaded: ").contains("line");
        assertThat(err().lines()).hasSize(1);
    }

    @Test
    void testAProjectWithoutNameIsReportedWithTheReason() throws Exception {
        Path nameless = Files.writeString(dir.resolve("nameless.m3uproj"), "---\ninputs: []\n");

        assertThat(run("-r", nameless.toString())).isEqualTo(CommandLineRunner.USAGE);
        assertThat(err()).contains("project-file could not be loaded: the project has no name");
    }

    @Test
    void testALoaderThatOnlyLoggedTheReasonPointsToVerbose() throws Exception {
        Path file = Files.writeString(dir.resolve("logged.m3uproj"), "---\nname: logged\n");

        assertThat(run(runner(path -> null), "-r", file.toString())).isEqualTo(CommandLineRunner.USAGE);
        assertThat(err()).contains("project-file could not be loaded (use --verbose for details)");
    }

    @Test
    void testAnOutputThatCannotBeWrittenIsReportedWithTheReason() throws Exception {
        // the playlist is a file, so no file can be written below it
        output = playlist.resolve("out.m3u");

        assertThat(run("-q", "-r", project("demo", playlist).toString())).isEqualTo(CommandLineRunner.FAILED);
        List<String> lines = err().lines().toList();
        assertThat(lines).allSatisfy(line -> assertThat(line).startsWith("demo ("));
        assertThat(lines).anySatisfy(line -> assertThat(line).contains("could not be written"));
        assertThat(lines).hasSizeGreaterThan(1)
                .anySatisfy(line -> assertThat(line).contains("File Output: ", "out.m3u"));
    }

    @Test
    void testAProjectWithoutOutputs() throws Exception {
        Path project = Files.writeString(dir.resolve("nooutput.m3uproj"),
                "---\nname: nooutput\ninputs:\n  - type: FileInput\n    source: \"%s\"\n".formatted(playlist));

        assertThat(run("-r", project.toString())).isEqualTo(CommandLineRunner.FAILED);
        assertThat(err()).contains("the project has no outputs");
        // a dry run needs no outputs
        assertThat(run("-n", "-r", project.toString())).isEqualTo(CommandLineRunner.OK);
    }

    /**
     * Removes all entries.
     */
    private static class RemoveAllFilter implements Filter {
        {
            PluginStates.enabled(this).set(true);
        }

        @Override
        public List<Entry> filter(List<Entry> list) {
            return List.of();
        }

        @Override
        public String describeRemoval(Entry entry, List<Entry> input) {
            return "all removed";
        }

        @Override
        public boolean isConfigurable() {
            return false;
        }

        @Override
        public boolean configure(Window owner) {
            // nothing to configure
            return true;
        }

        @Override
        public String getName() {
            return "Remove All";
        }

        @Override
        public String getDescription() {
            return "removes all entries";
        }
    }

    @Test
    void testThePluginsAreListedWithTheJarsNotLoaded(@org.junit.jupiter.api.io.TempDir Path extensions) throws Exception {
        org.bitpunk.m3uedit.testsupport.ExamplePluginJar.build(extensions, "radio-filter.jar");
        java.nio.file.Files.writeString(extensions.resolve("broken.jar"), "not a jar");
        org.bitpunk.m3uedit.plugins.PluginJars jars = org.bitpunk.m3uedit.plugins.PluginJars.load(extensions,
                getClass().getClassLoader());
        List<org.bitpunk.m3uedit.plugins.PluginDescriptor<?>> plugins = new java.util.ArrayList<>(
                org.bitpunk.m3uedit.plugins.AbstractPluginService.of(org.bitpunk.m3uedit.api.Filter.class, jars)
                        .getDescriptors());
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();

        CommandLineRunner.listPlugins(new java.io.PrintStream(bytes, true, java.nio.charset.StandardCharsets.UTF_8),
                plugins, jars);

        String listed = bytes.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(listed).contains("Filter    UniqueNameFilter", "Unique Name Filter",
                "org.bitpunk.m3uedit.example.RadioFilter", "Radio Filter (example)  (radio-filter.jar)",
                "Not loaded:", "broken.jar: not a jar");
    }

    @Test
    void testAProjectWithPluginsThatAreNotInstalledIsNotWritten() throws Exception {
        Path input = Files.writeString(dir.resolve("in.m3u"), "#EXTM3U\n#EXTINF:-1,Das Erste\nhttp://example.com/ard\n");
        Path project = Files.writeString(dir.resolve("missing.m3uproj"), """
                name: missing
                inputs:
                  - type: FileInput
                    source: "%s"
                filters:
                  - type: de.example.RadioFilter
                    enabled: true
                outputs:
                  - type: FileOutput
                    output: %s
                """.formatted(input, output.toUri()));

        int exitCode = run("--run", project.toString());

        assertThat(exitCode).isEqualTo(CommandLineRunner.FAILED);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("plugins not installed: de.example.RadioFilter",
                "the playlist is not written");
        assertThat(output).doesNotExist();
    }
}
