package serviciodechat;

import javax.sound.sampled.*;

public class AudioPlayer {

    public void play(byte[] pcmBytes) {
        if (pcmBytes == null || pcmBytes.length == 0) return;

        new Thread(() -> {
            try {
                AudioFormat format = AudioRecorder.VOICE_FORMAT;
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);

                SourceDataLine speakers = (SourceDataLine) AudioSystem.getLine(info);
                speakers.open(format);
                speakers.start();

                speakers.write(pcmBytes, 0, pcmBytes.length);

                speakers.drain();
                speakers.stop();
                speakers.close();

            } catch (Exception e) {
                e.printStackTrace();
            }
        }, "AudioPlayerThread").start();
    }
}