# RentAR — AI & AR-Enabled Rental Housing Platform

An Android application that helps renters and landlords in Nairobi evaluate and visualise housing options in real time. It combines a machine learning rent-prediction engine with a native augmented reality module for spatial property visualisation.

## Overview

- **Rent prediction**: a LightGBM model trained on 580 real Nairobi rental listings estimates a fair market price for a property (MAE: KES 4,429.52, RMSE: KES 6,991.54, R²: 0.9737).
- **AR visualisation**: a Google ARCore-based module performs markerless, SLAM-based surface detection and spatial anchoring, letting users view property imagery and details overlaid on their physical environment in real time.
- **Backend**: Firebase (Firestore, Auth, Storage) handles property listings, authentication, and media storage; a cloud-hosted prediction API serves the ML model.

Validated with 17 users using the System Usability Scale — mean score of **84.12 ("Excellent")**.

## Repository structure

## Tech stack

| Layer | Tools |
|---|---|
| AR / Spatial | Google ARCore SDK — plane detection, motion tracking, spatial anchoring |
| Mobile app | Kotlin, Android Studio |
| Machine learning | Python, LightGBM, scikit-learn, Pandas/NumPy |
| Backend | Firebase Firestore, Firebase Auth, Firebase Storage |
| Validation | System Usability Scale (SUS) |

## Getting started

1. Clone the repo and open `android-app/` in Android Studio.
2. Create your own Firebase project, download `google-services.json`, and place it in `android-app/app/` (use `app/google-services.json.example` as a reference for the expected structure — the real config file is intentionally excluded from this repo).
3. Sync Gradle and run on an ARCore-supported device or emulator.

## Demo

AR demo video: [drive.google.com/file/d/1Xap3mb9hFyLIAl8zgXSye7Z7n4uJL5_4](https://drive.google.com/file/d/1Xap3mb9hFyLIAl8zgXSye7Z7n4uJL5_4/view?usp=drive_link)

## Background

Built as part of an MSc research project into machine learning and augmented reality for rental housing prediction and visualisation in Nairobi. Supporting materials (SUS questionnaires, evaluation data) are included in this repository.

## Author

Baraka Mitigoa — [github.com/bmitigoa](https://github.com/bmitigoa) · [linkedin.com/in/baraka-mitigoa](https://linkedin.com/in/baraka-mitigoa)
