package com.emo.launchai;
interface LiveVoice extends AutoCloseable {
    void microphone(short[] samples,int n);
    void interrupt(boolean cancel);
    void localSpeech(boolean active);
    boolean isBusy();
    void close();
}
