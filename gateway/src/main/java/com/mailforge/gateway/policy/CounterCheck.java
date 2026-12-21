package com.mailforge.gateway.policy;

public record CounterCheck(String subjectType, long subjectId, CounterWindow window, int limit) {

    public boolean limited() {
        return limit > 0;
    }
}
