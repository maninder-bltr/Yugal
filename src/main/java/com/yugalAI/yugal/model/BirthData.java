package com.yugalAI.yugal.model;

import lombok.*;

import java.time.LocalDateTime;
import java.time.ZoneId;

@Data
@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BirthData {
    private LocalDateTime localDateTime;
    private ZoneId zoneId;
    private double latitude;
    private double longitude;
    private String name;
}
