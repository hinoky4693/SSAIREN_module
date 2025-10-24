package com.example.mockmed.models;

import java.util.Map;

public class QuestionnaireDraft {
    public String sessionId;
    public Map<String, String> fields;

    @Override public String toString() {
        return "QuestionnaireDraft{sessionId='" + sessionId + "', fields=" + fields + "}";
    }
}
