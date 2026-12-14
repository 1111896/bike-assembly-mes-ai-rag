package com.bikeassembly.dto.message;

import java.io.Serializable;

public record MesGraphRefreshEvent(String triggerType) implements Serializable { }
