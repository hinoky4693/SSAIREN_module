package com.example.mockmed;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

public class FakeLifecycleOwner implements LifecycleOwner {
    private final LifecycleRegistry registry = new LifecycleRegistry(this);
    public FakeLifecycleOwner() { registry.setCurrentState(Lifecycle.State.STARTED); }
    @Override public Lifecycle getLifecycle() { return registry; }
}
