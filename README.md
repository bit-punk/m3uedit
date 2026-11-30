![maven workflow](https://github.com/bit-punk/m3uedit/actions/workflows/maven.yml/badge.svg)
![latest release](https://img.shields.io/github/v/release/bit-punk/m3uedit)
![license](https://img.shields.io/github/license/bit-punk/m3uedit)

# M3UEditor

<img src="./images/m3uedit_main.png" width="600" alt="The main window: the pipeline on the left, the playlist on the right"/>

M3UEditor is a small desktop editor written in Java based on JavaFX for managing m3u-playlist files: it collects the
entries of several sources, filters, sorts and enriches them and writes the resulting playlist.

* load playlists from local files, URLs, a FritzBox, [iptv-org](https://github.com/iptv-org/iptv) (by country,
  category, language, region or single channels) and SFTP servers
* filter them automatically: channel names (regular expressions), SD channels, duplicate names and URLs, unreachable
  streams
* sort them alphabetically or by a preferred channel order
* see the whole pipeline at a glance and compare the entries before and after each step in a side-by-side diff,
  including the reason why a filter removed an entry
* edit, add, remove, reorder, copy and paste single entries, with undo and redo, shown with the logos of the
  channels, and play them in an external player (VLC by default)
* add a programme guide (EPG) from XMLTV sources and browse it in a TV-like programme guide
* write the playlist to a local file or an SFTP server
* save everything as a project to re-create the playlist later on, also without user interface from the command
  line, e.g. as a cron job
* extensible by plugins of other parties (inputs, filters, sorters, enrichers, outputs)
* in English or German, with a light or dark theme

M3UEditor does not provide any streams or programme guides itself: it only edits playlists of sources you choose.
Please make sure you are allowed to use the streams of your playlists.

<img src="./images/m3uedit_epg.png" width="600" alt="The programme guide"/>

## Download

Ready-to-run application images for Linux, Windows and macOS are attached to each
[release](https://github.com/bit-punk/m3uedit/releases). They include a Java runtime, so neither Java nor JavaFX has
to be installed:

| Platform | File                           | Start                                     |
|----------|--------------------------------|-------------------------------------------|
| Linux    | `m3uedit-<version>-linux.tar.gz` | `m3uedit/bin/m3uedit`                   |
| Windows  | `m3uedit-<version>-windows.zip`  | `m3uedit\m3uedit.exe`                   |
| macOS    | `m3uedit-<version>-macos.tar.gz` | `m3uedit.app` (built for Apple Silicon) |

### First start

The applications are not signed yet, so Windows and macOS warn about an unknown app on the first start:

* **Windows:** Microsoft Defender SmartScreen shows "Windows protected your PC" ("Der Computer wurde durch Windows
  geschützt") and only offers "Don't run". Click "More info" ("Weitere Informationen"), the publisher is shown as
  "Unknown publisher", then "Run anyway" ("Trotzdem ausführen"). Windows remembers the decision for this `m3uedit.exe`.
* **macOS:** the app "cannot be opened because Apple cannot check it for malicious software". Close the message,
  open System Settings &rarr; Privacy & Security and click "Open Anyway" next to the note about m3uedit (on macOS 14
  and earlier opening the app via its context menu ("Open") is enough). Alternatively remove the quarantine flag
  using `xattr -dr com.apple.quarantine m3uedit.app`.

## Getting started

1. Create a new project on the start screen.
2. Add one or more inputs, e.g. the playlist of your FritzBox or the channels of a country from iptv-org.
3. Enable the filters and the sorter you need; the pipeline shows how many entries each step removes or moves, and
   the diff shows which ones.
4. Optionally enable the EPG Enricher to get a programme guide for your channels.
5. Add an output (a local file or an SFTP server) and save the playlist.
6. Save the project, so the playlist can be re-created with the current channels of your inputs later on.

## Documentation

* [User guide](docs/user-guide.md): projects, the pipeline and its plugins, editing the playlist, the diff, the
  programme guide, keyboard shortcuts
* [Configuration](docs/configuration.md): the configuration dialog and the configuration files
* [Command-line mode](docs/command-line.md): running projects without user interface, e.g. as a cron job
* [Development](docs/development.md): building, the architecture, versions and releases
* [Writing plugins](docs/plugins.md): plugins of your own against the published plugin API, from an empty project to
  an installed jar
* [Code signing policy](#code-signing-policy): who signs the Windows application and the privacy policy

## Contributing

Bug reports, ideas and pull requests are welcome, see [CONTRIBUTING.md](CONTRIBUTING.md).

## Code signing policy

Free code signing provided by [SignPath.io](https://about.signpath.io), certificate by
[SignPath Foundation](https://signpath.org)

The Windows application (`m3uedit.exe` of `m3uedit-<version>-windows.zip`) is signed by the release workflow
(`.github/workflows/release.yml`) from the sources of the release's tag, built on GitHub-hosted runners; libraries of
other projects bundled with it, e.g. the Java runtime, are not signed with this certificate. Signing has been applied
for: until the first signed release, the downloads are unsigned (see [First start](#first-start)).

Team roles:

* Committers and reviewers: [bit-punk](https://github.com/bit-punk)
* Approvers: [bit-punk](https://github.com/bit-punk)

Every change by someone else (pull request) is reviewed by a committer, and every signing request is approved by an
approver.

### Privacy policy

This program will not transfer any information to other networked systems unless specifically requested by the user
or the person installing or operating it.

m3uedit only connects to the servers the user has entered or chosen: the inputs of a project (playlist URLs, a
FritzBox, SFTP servers, iptv-org), the EPG sources of the programme guide, the streams and channel logos of the
playlists, and the outputs. No usage data is collected.

## License

M3UEditor is licensed under the [MIT License](LICENSE.md).
