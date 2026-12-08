package com.barber.resevation.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PlatformCoverImageUpdateRequest {

    @Size(max = 500, message = "Kapak fotoğrafı URL'i en fazla 500 karakter olabilir.")
    @Pattern(
            regexp = "^$|^(https?://|/).+",
            message = "Kapak fotoğrafı geçerli bir http(s) URL veya '/' ile başlayan yol olmalıdır."
    )
    private String coverImageUrl;
}
