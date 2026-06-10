package com.forwardos.config;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class LocalModeService {

    private final AtomicBoolean localMode = new AtomicBoolean(false);

    public LocalModeService(Environment env) {
        String val = env.getProperty("FEATURE_LOCAL_MODE");
        if (val != null) {
            this.localMode.set(Boolean.parseBoolean(val));
        }
    }

    public boolean isLocalMode() {
        return localMode.get();
    }

    public void setLocalMode(boolean on) {
        localMode.set(on);
    }
}

