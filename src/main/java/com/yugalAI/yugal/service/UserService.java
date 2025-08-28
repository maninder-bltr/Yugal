package com.yugalAI.yugal.service;

import com.yugalAI.yugal.dto.UserRegistrationDto;
import com.yugalAI.yugal.entity.User;
import com.yugalAI.yugal.entity.UserPhoto;
import com.yugalAI.yugal.entity.UserPreferences;
import com.yugalAI.yugal.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class UserService {
    private final UserRepository userRepository;
    private BCryptPasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public UUID registerUser(UserRegistrationDto dto) {
        User user = User.builder()
                .name(dto.getName())
                .gender(dto.getGender())
                .dob(dto.getDob())
                .birthTime(dto.getBirthTime())
                .birthPlace(dto.getBirthPlace())
                .latitude(dto.getLatitude() != null ? dto.getLatitude() : deriveLatitude(dto.getBirthPlace()))
                .longitude(dto.getLongitude() != null ? dto.getLongitude() : deriveLongitude(dto.getBirthPlace()))
                .timezone(dto.getTimezone() != null ? dto.getTimezone() : deriveTimezone(dto.getBirthPlace()))
                .bio(dto.getBio())
                .email(dto.getEmail())
                .phone(dto.getPhone())
                .passwordHash(passwordEncoder.encode(dto.getPassword()))
                .build();

        UserPreferences preferences = UserPreferences.builder()
                .userId(user.getId())
                .ageMin(dto.getAgeMin())
                .ageMax(dto.getAgeMax())
                .locationRadiusKm(dto.getLocationRadiusKm())
                .prefersManglik(dto.getPrefersManglik())
                .religions(dto.getReligions())
                .castes(dto.getCastes())
                .build();

        user.setPreferences(preferences);

        if (dto.getProfilePhotoUrl() != null) {
            UserPhoto photo = UserPhoto.builder()
                    .photoUrl(dto.getProfilePhotoUrl())
                    .isProfile(true)
                    .user(user)
                    .build();
            user.setPhotos(List.of(photo));
        }

        userRepository.save(user);
        return user.getId();
    }

    public User getUserById(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Transactional
    public void updateUser(UUID id, UserRegistrationDto dto) {
        User user = getUserById(id);
        user.setDob(dto.getDob());
        user.setBirthTime(dto.getBirthTime());
        user.setBirthPlace(dto.getBirthPlace());
        user.setLatitude(dto.getLatitude() != null ? dto.getLatitude() : deriveLatitude(dto.getBirthPlace()));
        user.setLongitude(dto.getLongitude() != null ? dto.getLongitude() : deriveLongitude(dto.getBirthPlace()));
        user.setTimezone(dto.getTimezone() != null ? dto.getTimezone() : deriveTimezone(dto.getBirthPlace()));
        user.setBio(dto.getBio());
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        if (dto.getPassword() != null && !dto.getPassword().isEmpty()) {
            user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        }
        userRepository.save(user);
    }

    private Double deriveLatitude(String place) { return 0.0; } // Implement with geocoding API
    private Double deriveLongitude(String place) { return 0.0; }
    private String deriveTimezone(String place) { return "Asia/Kolkata"; }
}
