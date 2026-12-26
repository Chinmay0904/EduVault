package com.studentrecords.dto;

import jakarta.validation.constraints.*;

public record AcademicCorrection(@NotNull Long programId, @Min(1) @NotNull Integer semester,
                                 @Size(max = 200) String reason) {}
