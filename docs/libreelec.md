# Example: LibreELEC on a Raspberry Pi

A media center like [LibreELEC](https://libreelec.tv) (Kodi) can keep its playlist up to date itself, by running
the [command-line mode](command-line.md) of m3uedit once after each start. The project is created on a desktop with
the user interface and copied to the device; Kodi's IPTV client (e.g. *PVR IPTV Simple Client*) then reads the
playlist written there.

LibreELEC has no package manager, and its system is read-only: everything is installed below `/storage`, which is
also the home directory (`$HOME`, `~`). The commands below are run on the device, logged in with `ssh root@libreelec`
(enable SSH in Kodi under *Settings → LibreELEC → Services*), except the `scp` commands, which are run on the desktop.

* [A Java runtime of the right architecture](#a-java-runtime-of-the-right-architecture)
* [m3uedit and the project](#m3uedit-and-the-project)
* [A script running the project](#a-script-running-the-project)
* [Running it after each start](#running-it-after-each-start)
* [Alternatively: a cron job](#alternatively-a-cron-job)
* [Testing and troubleshooting](#testing-and-troubleshooting)

## A Java runtime of the right architecture

The Linux download of the releases bundles a runtime for x86_64 PCs and does not run on a Raspberry Pi. The jar of
the releases (`m3uedit-<version>-linux.jar`) runs on any architecture in the command-line mode, with a Java 25 runtime
(a JRE is enough) of the architecture of the device. Find it out:

```bash
grep ARCH /etc/os-release   # e.g. LIBREELEC_ARCH="RPi4.aarch64" or "RPi2.arm"
ls /lib/ld-linux*           # ld-linux-aarch64.so.1: 64-bit, ld-linux-armhf.so.3: 32-bit ARM
```

`uname -m` is not enough: many LibreELEC builds for the Raspberry Pi run a 64-bit kernel (`aarch64`) with 32-bit
programs, and the runtime has to match the programs.

| Architecture                      | Java 25 runtime                                                                      |
|-----------------------------------|--------------------------------------------------------------------------------------|
| 64-bit (`aarch64`)                | e.g. [Eclipse Temurin](https://adoptium.net/temurin/releases/?os=linux&arch=aarch64&package_type=jre&version=25), Linux aarch64 |
| 32-bit ARM (`arm`, armhf)         | e.g. [BellSoft Liberica](https://bell-sw.com/pages/downloads/), Linux ARM 32-bit HardFloat (`linux-arm32-vfp-hflt`); Temurin offers Java 25 only for aarch64, Azul Zulu 32-bit ARM only up to Java 17 |

Download the `.tar.gz` of the JRE (with `wget` on the device, or on the desktop and copy it with `scp`) and unpack it
to `/storage/java` (the archive contains one directory, which becomes `/storage/java`):

```bash
mkdir /storage/java.tmp
tar xzf <the downloaded JRE>.tar.gz -C /storage/java.tmp
mv /storage/java.tmp/* /storage/java
rmdir /storage/java.tmp
/storage/java/bin/java -version
```

A runtime of the wrong architecture fails with a confusing error of the shell, e.g.
`/storage/java/bin/java: line 1: ELF…: not found`.

## m3uedit and the project

Copy the jar and the project-file to `/storage/m3uedit`, from the desktop:

```bash
ssh root@libreelec mkdir -p /storage/m3uedit
scp m3uedit-<version>-linux.jar root@libreelec:/storage/m3uedit/m3uedit.jar
scp ~/playlists/tv.m3uproj root@libreelec:/storage/m3uedit/
```

Then adjust the project-file to the device (with `nano /storage/m3uedit/tv.m3uproj`):

* **Local files:** the paths of file outputs (and file inputs) are those of the desktop. Write the playlist to a
  path on the device and point the IPTV client to it, e.g.
  ```yaml
  outputs:
    - type: FileOutput
      output: file:///storage/playlists/tv.m3u
  ```
  The directory has to exist (`mkdir -p /storage/playlists`).
* **SFTP:** host keys are checked against `/storage/.ssh/known_hosts`, unknown hosts are rejected. Copy the line of
  the server from the `~/.ssh/known_hosts` of the desktop (`ssh-keygen -F <host>` shows it) to that file. The
  passwords are set in the script below.
* **Plugins of other parties:** copy their jars to `/storage/.m3uedit/extensions`. A project using a plugin that is
  not installed is not run.

Use the same version of m3uedit on the desktop and on the device: a project saved with a newer version may use
plugins the older jar does not know, so it is not run (exit code 1).

## A script running the project

A small script keeps the settings in one place: the SFTP passwords (see
[SFTP passwords](command-line.md#sftp-passwords)), the memory of the runtime and a log file, as nobody sees the output
of a run on the device. Create
`/storage/m3uedit/run.sh`:

```sh
#!/bin/sh
# updates the playlist of Kodi; called by m3uedit.service (or cron)
export M3UEDIT_SFTP_PASSWORD='…'

cd /storage/m3uedit || exit 1
/storage/java/bin/java -Xmx256m -Djava.awt.headless=true -jar m3uedit.jar --quiet --run tv.m3uproj \
    >> m3uedit.log 2>&1
status=$?
[ $status -ne 0 ] && echo "$(date '+%F %T') exit code $status" >> m3uedit.log
exit $status
```

and make it executable, only for its owner, as it contains passwords:

```bash
chmod 700 /storage/m3uedit/run.sh
```

* `-Xmx256m` limits the memory of the runtime, which would otherwise take a quarter of the memory of the device;
  raise it for very large playlists.
* `--quiet` only writes errors, so the log only grows when something went wrong.

## Running it after each start

A media center is usually only switched on to watch TV, so a nightly job would never run. A systemd service runs the
project once after each start. Create `/storage/.config/system.d/m3uedit.service`:

```ini
[Unit]
Description=Update the playlist with m3uedit
Wants=network-online.target
After=network-online.target

[Service]
Type=oneshot
ExecStart=/storage/m3uedit/run.sh
# do not slow down Kodi
Nice=19
IOSchedulingClass=idle
# the run may take minutes, e.g. with the Reachable URL Filter
TimeoutStartSec=30min

[Install]
WantedBy=kodi.target
```

and enable it:

```bash
systemctl daemon-reload
systemctl enable m3uedit.service
```

If the network is not up yet when the service starts, the inputs cannot be read and the playlist of the last run is
kept (see [When the playlist is written](command-line.md#when-the-playlist-is-written)); enable *Wait for network
before starting Kodi* under *Settings → LibreELEC → Network* if this happens.

**Before or in parallel to Kodi:** the service above runs in parallel to Kodi. Kodi starts at once, but its IPTV
client may still load the playlist of the previous run: the new playlist is used from the next start, or when the
client refreshes it (see the settings of the client). To have Kodi always start with a fresh playlist, add
`Before=kodi.service` to `[Unit]`; then Kodi waits until the run has finished, which may take minutes with the
Reachable URL Filter.

## Alternatively: a cron job

For a device that runs all the time, a cron job (`crontab -e`) updates the playlist e.g. every night at 4:00:

```
0 4 * * * /storage/m3uedit/run.sh
```

Cron uses the time zone of the system, set in Kodi under *Settings → Interface → Regional*.

## Testing and troubleshooting

Run the project once by hand, without writing the playlist:

```bash
cd /storage/m3uedit
/storage/java/bin/java -Djava.awt.headless=true -jar m3uedit.jar --dry-run --verbose --run tv.m3uproj
```

Then test the service and look at its result and the log:

```bash
systemctl start m3uedit.service
systemctl status m3uedit.service
cat /storage/m3uedit/m3uedit.log
```

`--list-plugins` shows the plugins found on the device, including those of `/storage/.m3uedit/extensions`; the
[exit codes](command-line.md#exit-codes) tell what went wrong.
