package serviciodechat;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;

public class AudioRecorder {

    private TargetDataLine line;
    private ByteArrayOutputStream out;
    private volatile boolean recording = false;

    // Formato recomendado para voz (ligero)
    public static AudioFormat VOICE_FORMAT = new AudioFormat(
            8000.0f,   // sample rate
            16,        // sample size in bits
            1,         // channels (mono)
            true,      // signed
            false      // little-endian
    );

    public void start() throws LineUnavailableException {
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, VOICE_FORMAT);
        line = (TargetDataLine) AudioSystem.getLine(info);
        line.open(VOICE_FORMAT);
        line.start();

        out = new ByteArrayOutputStream();
        recording = true;

        Thread t = new Thread(() -> {
            byte[] buffer = new byte[1024];
            while (recording) {
                int n = line.read(buffer, 0, buffer.length);
                if (n > 0) out.write(buffer, 0, n);
            }
        }, "AudioRecorderThread");
        t.setDaemon(true);
        t.start();
    }

    public byte[] stop() {
        recording = false;
        try {
            if (line != null) {
                line.stop();
                line.close();
            }
        } catch (Exception ignored) {}

        return (out != null) ? out.toByteArray() : new byte[0];
    }

    public boolean isRecording() {
        return recording;
    }
}
