package com.yugalAI.yugal.dto;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Mahadasha {
    private String lord;
    private LocalDate start;
    private LocalDate end;
}
