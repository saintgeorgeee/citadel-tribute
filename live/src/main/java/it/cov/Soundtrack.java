package it.cov;

import java.io.*;
import java.nio.file.*;
import javax.sound.sampled.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

record Soundtrack(Resource pack) {
    private static final Path FILE = Path.of("config", "cov3d", "soundtrack.wav");

    static Soundtrack find() {
        if (Files.isRegularFile(FILE)) return new Soundtrack(null);
        return MinecraftClient.getInstance().getResourceManager()
            .getResource(Identifier.of("covsheep", "soundtrack.wav"))
            .map(Soundtrack::new).orElse(null);
    }

    AudioInputStream open() throws IOException, UnsupportedAudioFileException {
        var raw = new BufferedInputStream(pack == null ? Files.newInputStream(FILE) : pack.getInputStream());
        try {
            var audio = AudioSystem.getAudioInputStream(raw);
            var fmt = audio.getFormat();
            if (fmt.getSampleSizeInBits() != 16 || fmt.isBigEndian() ||
                !AudioFormat.Encoding.PCM_SIGNED.equals(fmt.getEncoding()))
                throw new IOException("Expected 16-bit PCM WAV");
            return audio;
        } catch (IOException | UnsupportedAudioFileException | RuntimeException e) {
            raw.close();
            throw e;
        }
    }

    static String status() {
        var track = find();
        if (track == null) return "No music found. Enable a Citadel pack in Options > Resource Packs.";
        String name = track.pack == null ? FILE + " (overrides packs)" : track.pack.getPackId();
        try (var audio = track.open()) {
            var fmt = audio.getFormat();
            if (audio.read(new byte[fmt.getFrameSize()]) <= 0) throw new IOException("Empty audio");
            long seconds = Math.round(audio.getFrameLength() / (double)fmt.getFrameRate());
            return "Music detected • " + name + " • WAV " + (int)fmt.getSampleRate() + " Hz" +
                (seconds > 0 ? " • %d:%02d".formatted(seconds / 60, seconds % 60) : "");
        } catch (Exception e) {
            return "Cannot read music from " + name + ". Rebuild the pack with a 16-bit PCM WAV.";
        }
    }
}
