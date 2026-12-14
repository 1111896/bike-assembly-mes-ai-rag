package com.bikeassembly.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class HomePreferenceDTO {
    @NotNull
    private List<String> shortcutKeys;
}
