**Kundali Matching & Suggestion Platform**: 
This project is a Spring Boot–based backend service that helps users generate their own Kundali, match Kundalis with potential partners, and receive daily suggestions.

**Features Implemented** : 

1) User Management & Onboarding -
    User registration and login
    Profile creation and editing
    Profile photo uploads
    Secure password hashing

2) Kundali Generation -
    Create a personal Kundali based on birth details (date, time, place)
    Charts and planetary positions computed using Swiss Ephemeris
    Kundalis stored securely in the user’s profile (encrypted in DB) for reuse

3) Kundali Matching -
    Manual matching: users can input/upload partner birth details
    Compatibility computed using:
    Ashtakoota Guna Milan (36-point system)
    Manglik Dosha detection
    Dasha Sandhi checks
    Planetary aspects and yogas
    Generates a detailed match report with compatibility score and remedies

4) Daily Suggestions -
    Automated suggestion engine runs daily at midnight
    Algorithm suggests 2–3 profiles per user based on:
    Astrological compatibility (60%)
    User preferences (20%)
    Geographic proximity (10%)
    Past interactions (10%)
    Bonus points for dosha/yoga complementarity
    Old suggestions are cleaned up automatically
    Suggestions stored in DB and sent as notifications
    Interaction Tracking
    Records user actions like LIKE, VIEW, BLOCK, MATCH
    Used to refine future suggestions
    Blocks completely exclude a user from suggestions

5) Tech Stack
    Java 21, Spring Boot 3, Hibernate/JPA
    Quartz for scheduled jobs
    PostgreSQL/MySQL (configurable)
    Swiss Ephemeris for astrology calculations

**Roadmap (Upcoming Features)**

-> Chat & Communication

Secure WebSocket-based chat between matched profiles
Support for text, emojis, and media (images)
End-to-end encryption for private messaging


-> Subscription & Monetization (Future)

Free Tier: Basic registration, self-Kundali view, 1 suggestion per week
Premium Tier: Unlimited Kundali generation, 2–3 daily suggestions, full match reports, chat access
Super Premium Tier: Advanced analytics (lifetime Dasha predictions), ad-free, profile boosts

-> Payment-Integration

-> Enhanced Matchmaking

-> Deeper cultural and interest-based filters (religion, caste, hobbies)

-> AI-powered recommendations combining astrology + personality alignment

-> Profile boosting for higher visibility

-> Smart recommendations based on interaction history

-> Admin Dashboard

-> User management and moderation tools

-> Analytics for matches, activity, and subscription trends
