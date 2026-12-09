package com.jobagent.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record Answer(@NotBlank @Size(max = 1000) String question, @Size(max = 4000) String answer,
                     ConfirmationType category) {}
