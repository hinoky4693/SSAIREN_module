package com.example.mockmed.models;

public class TranscriptChunk {
    public String sessionId;
    public long seq;
    public String text;
    public boolean isFinal;

    public TranscriptChunk(String sessionId, long seq, String text, boolean isFinal) {
        this.sessionId = sessionId;
        this.seq = seq;
        this.text = text;
        this.isFinal = isFinal;
    }
}
