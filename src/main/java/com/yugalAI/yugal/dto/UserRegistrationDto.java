package com.yugalAI.yugal.dto;

import com.yugalAI.yugal.enums.Gender;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserRegistrationDto {
    private String name;

    private Gender gender;

    private LocalDate dob;

    private LocalTime birthTime;

    private String birthPlace;

    private Double latitude;

    private Double longitude;

    private String timezone;

    private String bio;

    private String email;

    private String phone;

    private String password;

    private Integer ageMin;

    private Integer ageMax;

    private Integer locationRadiusKm;

    private Boolean prefersManglik;

    private String religions; // Comma-separated

    private String castes; // Comma-separated

    private String profilePhotoUrl;
}
