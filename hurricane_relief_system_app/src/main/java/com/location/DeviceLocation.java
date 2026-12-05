package com.location;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Reads the computer's location when the user chooses to share it.
 */
public class DeviceLocation {

    /**
     * Prevents creating a DeviceLocation object because its methods are static.
     */
    private DeviceLocation() {
    }

    /**
     * Gets coordinates from the Windows location service.
     * @return the coordinates reported by the computer
     * @throws IOException if location is unavailable or permission is denied
     * @throws InterruptedException if the location lookup is interrupted
     */
    public static Coordinates getCurrentCoordinates() throws IOException, InterruptedException {
        String operatingSystem = System.getProperty("os.name", "");
        if (!operatingSystem.startsWith("Windows")) {
            throw new IOException("Device location is unavailable on this computer.");
        }

        String windowsDirectory = System.getenv("SystemRoot");
        String powershell = windowsDirectory + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe";
        ProcessBuilder builder = new ProcessBuilder(powershell, "-NoProfile", "-NonInteractive",
                "-WindowStyle", "Hidden", "-Command", getLocationCommand());
        builder.redirectErrorStream(true);
        Process process = builder.start();
        try {
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                throw new IOException("Device location timed out.");
            }
            String result = readLocationResult(process);
            if (process.exitValue() != 0) {
                throw new IOException("Device location is unavailable or permission was denied.");
            }
            return readCoordinates(result);
        } finally {
            process.destroyForcibly();
        }
    }

    /**
     * Builds the command that asks Windows for location permission and coordinates.
     * No form values are included in this command.
     * @return the Windows location command
     */
    private static String getLocationCommand() {
        String command = "$ErrorActionPreference = 'Stop'\n";
        command += "Add-Type -AssemblyName System.Device\n";
        command += "$watcher = New-Object System.Device.Location.GeoCoordinateWatcher\n";
        command += "try {\n";
        command += "    $timer = [Diagnostics.Stopwatch]::StartNew()\n";
        command += "    $started = $watcher.TryStart($false, [TimeSpan]::FromSeconds(15))\n";
        command += "    while ($started -and $watcher.Position.Location.IsUnknown -and $watcher.Permission -ne 'Denied' -and $timer.Elapsed.TotalSeconds -lt 15) {\n";
        command += "        Start-Sleep -Milliseconds 100\n";
        command += "    }\n";
        command += "    if (!$started -or $watcher.Position.Location.IsUnknown) {\n";
        command += "        exit 1\n";
        command += "    }\n";
        command += "    $point = $watcher.Position.Location\n";
        command += "    $culture = [Globalization.CultureInfo]::InvariantCulture\n";
        command += "    Write-Output ($point.Latitude.ToString($culture) + ',' + $point.Longitude.ToString($culture))\n";
        command += "} finally {\n";
        command += "    $watcher.Dispose()\n";
        command += "}\n";
        return command;
    }

    /**
     * Reads the text returned by the location command.
     * @param process the Windows location process
     * @return the text returned by Windows
     * @throws IOException if the result cannot be read
     */
    private static String readLocationResult(Process process) throws IOException {
        StringBuilder result = new StringBuilder();
        InputStreamReader input = new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8);
        try (BufferedReader reader = new BufferedReader(input)) {
            String line = reader.readLine();
            while (line != null) {
                result.append(line);
                result.append('\n');
                line = reader.readLine();
            }
        }
        return result.toString().trim();
    }

    /**
     * Checks and converts the latitude and longitude returned by Windows.
     * @param result the coordinates separated by a comma
     * @return the coordinates reported by Windows
     * @throws IOException if the result does not contain valid coordinates
     */
    private static Coordinates readCoordinates(String result) throws IOException {
        String[] values = result.split(",");
        if (values.length != 2) {
            throw new IOException("The location provider returned invalid coordinates.");
        }
        try {
            double latitude = Double.parseDouble(values[0]);
            double longitude = Double.parseDouble(values[1]);
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                    || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
                throw new IOException("The location provider returned invalid coordinates.");
            }
            return new Coordinates(latitude, longitude);
        } catch (NumberFormatException exception) {
            throw new IOException("The location provider returned invalid coordinates.", exception);
        }
    }
}
