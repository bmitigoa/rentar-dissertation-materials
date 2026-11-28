# RentAR: Machine Learning and Augmented Reality for Rental Housing in Nairobi

[![Platform](https://img.shields.io/badge/platform-Android-3DDC84)](#tech-stack)
[![Language](https://img.shields.io/badge/Kotlin-Android%20Studio-7F52FF)](#tech-stack)
[![Model](https://img.shields.io/badge/model-LightGBM-9ACD32)](#machine-learning)
[![ORCID](https://img.shields.io/badge/ORCID-0009--0004--0349--2917-A6CE39)](https://orcid.org/0009-0004-0349-2917)

RentAR is an Android application that tells a renter whether an asking rent in Nairobi is fair, and lets them preview the property in augmented reality before visiting. It combines a LightGBM rent-prediction service, a rent-fairness classifier and an ARCore viewer in one app.

This repository holds the MSc dissertation materials for Strathmore University: the Android client, the dissertation, the usability-study data and the author version of the conference paper.

## Contents

- [Publication](#publication)
- [The problem](#the-problem)
- [How it works](#how-it-works)
- [Results](#results)
- [Machine learning](#machine-learning)
- [Rent fairness classification](#rent-fairness-classification)
- [Augmented reality module](#augmented-reality-module)
- [Android app](#android-app)
- [Repository structure](#repository-structure)
- [Tech stack](#tech-stack)
- [Getting started](#getting-started)
- [Limitations](#limitations)
- [Follow-up work](#follow-up-work)
- [Demo](#demo)
- [Author](#author)

## Publication

Mitigoa, B. and Shibwabo Kasamani, B. **A LightGBM and Augmented Reality-Based Model for Rental Housing Price Prediction and Visualisation.** Accepted for oral presentation at the African Smart Cities and Innovation Congress (ASCIC 2026); forthcoming in Springer *Lecture Notes in Networks and Systems*.

Author version: [`paper/`](paper/A_LightGBM_and_Augmented_Reality-Based_Model_for_Rental_Housing_Price_Prediction_and_Visualisation.pdf). The final Springer version will be linked here once it is released.

## The problem

Rental platforms in Nairobi work mostly as static noticeboards: photos and text, with no signal on whether the asking price is fair and no way to see the space in context. That information gap leaves renters, especially youth and newcomers to the city, exposed to overpriced or misrepresented listings. Smartphone penetration in Kenya is high, so a mobile-first tool can reach them directly.

## How it works

The prototype has four layers:

| Layer | Role |
|---|---|
| Android app | Search, listing upload, rent band display, AR view |
| Backend API | REST/JSON endpoints, input validation, authentication, rent-ratio logic |
| ML prediction service | Feature engineering and the trained LightGBM pipeline, served as a cloud API |
| Firebase | Firestore stores listings, quoted and predicted rents and rent bands; Storage holds listing images; Auth handles sign-in |

When a landlord submits a listing, the backend requests a prediction, compares it with the quoted rent, stores the result and returns it to the app, which shows it in the standard view and in AR. Users have one of three roles: tenant, landlord or admin. Admins review and approve listings before they appear.

## Results

Evaluation combined a held-out test set (n = 116), 5-fold cross-validation, a comparison against three baseline learners, functional and performance testing, and a System Usability Scale (SUS) study.

| Measure | Result |
|---|---|
| Test R² | 0.724 |
| Test MAPE | 25.31% |
| Test MAE / RMSE | KES 14,887.59 / KES 22,677.86 |
| Cross-validated R² and MAPE | 0.736 ± 0.125 and 25.2% ± 0.7% |
| Mean prediction latency | 1.86 s |
| Functional test cases | All passed |
| SUS score (17 participants) | 84.12 |

### Baseline comparison (same features, split and log target)

| Model | MAE (KES) | RMSE (KES) | R² | MAPE | CV R² |
|---|---|---|---|---|---|
| Hedonic linear (ridge) | 14,364.94 | 21,428.62 | 0.753 | 27.25% | 0.749 ± 0.088 |
| Random Forest | 15,001.42 | 23,015.71 | 0.715 | 25.53% | 0.741 ± 0.071 |
| XGBoost | 16,108.32 | 24,921.02 | 0.666 | 26.21% | 0.740 ± 0.097 |
| **LightGBM (proposed)** | 14,887.59 | 22,677.86 | 0.724 | 25.31% | 0.736 ± 0.125 |

All four learners fall within one standard deviation of each other in cross-validation, so none is clearly superior on this dataset. LightGBM was kept for the deployed system because it matched the stronger baselines, infers quickly and handles missing values natively.

Error varies by income band: MAPE is 40.2% in low-income, 17.4% in middle-income and 24.3% in high-income areas.

## Machine learning

**Data.** 580 verified rental listings from three Nairobi platforms (Jiji, Property24, Kenya Property Centre), collected with open-source crawling scripts and checked against Kenya National Bureau of Statistics (KNBS) housing benchmarks. Purposive sampling targeted formal one- to three-bedroom apartments and maisonettes. Listings were excluded if incomplete, outside Nairobi County, in informal settlements, commercial, duplicated across platforms, older than twelve months, or more than ±30% from KNBS benchmark rents.

**Features.** The final input has 1,334 dimensions:

| Group | Examples | Count |
|---|---|---|
| Numeric | Bedrooms, bathrooms, total rooms, bathroom-to-bedroom ratio, neighbourhood rent statistics | 9 |
| Binary | Parking, security, gym, pool, lift, internet, en-suite, furnished | 26 |
| One-hot | Location, platform, property type, estate | 43 |
| Text | TF-IDF of listing titles (unigrams and bigrams) | 1,256 |

Neighbourhood statistics (mean rent, median rent, listing count) are computed on the training partition only, smoothed towards the global mean, with a global fallback for neighbourhoods unseen in training. The deployed API applies the same fallback.

**Leakage control.** Features derived from the rent itself, such as price per bedroom and price per bathroom, were excluded. An earlier configuration that included them reported an apparent R² of about 0.97 on the same test set, which shows how such features inflate accuracy. The headline result is therefore the leakage-free 0.724.

**Training.** Stratified 80:20 split on neighbourhood income band (464 train, 116 test); log-transformed target; 2,000 boosting rounds, learning rate 0.03, 64 leaves, minimum 15 samples per leaf, 0.85 row and column subsampling, L1 and L2 regularisation of 0.2. Cross-validation recomputes the location statistics within each fold so no validation rent informs the features.

## Rent fairness classification

The app turns a prediction into a signal by comparing the quoted rent with the predicted rent:

```
rent ratio = quoted rent / predicted rent
```

| Rent ratio | Band | Meaning |
|---|---|---|
| below 0.85 | LOW | Quoted rent well below predicted market value |
| 0.85 to 1.15 | FAIR | Quoted rent close to predicted market value |
| above 1.15 | HIGH | Quoted rent well above predicted market value |

Example: a listing quoted at KES 150,000 with a predicted rent of KES 163,789.22 has a ratio of 0.916 and is classed FAIR. Treating each test listing's observed rent as its quoted rent, 51.7% fall in FAIR, 27.6% in LOW and 20.7% in HIGH. Because the model's average error exceeds the ±15% margin, the band is presented as a prompt for further comparison, not a verdict on the listing.

## Augmented reality module

Choosing "View in AR" starts the camera and motion tracking. Google ARCore detects horizontal surfaces and anchors a floating two-dimensional panel to one, showing the listing's photographs, title, location, room count and rent. The panel stays anchored as the user moves, so it can be viewed from different positions. The module places existing listing photos in the user's space; it does not build a three-dimensional model, mesh or point cloud of the interior. An AR fallback screen is provided for devices without ARCore support.

## Android app

Kotlin, single-module Android project (`minSdk 24`, `targetSdk 36`).

| Area | Main files in `app/src/main/java/com/example/rentar/` |
|---|---|
| Sign-in and roles | `LoginActivity`, `RegisterActivity`, `AuthManager`, `RoleRouter`, `UserRole` |
| Tenant | `TenantDashboardActivity`, `PropertyListActivity`, `PropertyDetailActivity` |
| Landlord | `LandlordDashboardActivity`, `PropertyUploadActivity`, `LandlordPropertiesActivity` |
| Admin | `AdminDashboardActivity`, `AdminApprovalsActivity`, `AdminReviewPropertyActivity` |
| Prediction | `PredictionFormActivity`, `PredictionResultActivity`, `PredictionEngine`, `RentUtils`, `ApiClient`, `RentApiService` |
| AR | `ARViewActivity`, `ARFullscreenImageActivity`, `ARFallbackActivity`, `ARBackgroundRenderer` |
| Evaluation | `PerformanceTestActivity` (latency measurement) |

## Repository structure

| Path | Contents |
|---|---|
| `paper/` | Author version of the conference paper |
| `android-app/` | Kotlin Android client (ARCore, Firebase, prediction API client) |
| `A Machine Learning-based Mobile Application ... in Nairobi .pdf` | MSc dissertation |
| `SUS 1-17 .pdf` | Completed System Usability Scale questionnaires from the 17 participants |

The model training pipeline and the hosted prediction API are not part of this repository. The app talks to the API through `ApiClient` and `RentApiService`.

## Tech stack

| Layer | Tools |
|---|---|
| Mobile app | Kotlin, Android Studio, Retrofit, OkHttp, Coil, Kotlin coroutines |
| AR / spatial | Google ARCore: plane detection, motion tracking, spatial anchoring |
| Machine learning | Python, LightGBM, scikit-learn, XGBoost, Pandas, NumPy |
| Prediction service | Cloud-hosted REST API documented with Swagger (OpenAPI) |
| Backend | Firebase Firestore, Auth and Storage |
| Validation | System Usability Scale (SUS), functional and latency testing |

## Getting started

Requirements: Android Studio, a Firebase project of your own, and an ARCore-supported physical device (an emulator cannot show the full AR experience).

1. Clone the repo and open `android-app/` in Android Studio.
2. Create a Firebase project and enable Authentication, Firestore and Storage.
3. Download `google-services.json` and place it in `android-app/app/`. Use `app/google-services.json.example` as a reference for the structure; the real config file is intentionally excluded from this repo.
4. Point the prediction client (`ApiClient`) at your own prediction API deployment.
5. Sync Gradle, then run on an ARCore-supported device.

## Limitations

- The model was trained on 580 listings from one city, so moderate accuracy (MAPE about 25%) is expected; rent bands are indicative guidance.
- Error is highest on low rents in relative terms and on high-end units in absolute terms.
- The AR view shows a 2D photo-and-rent panel, not a 3D reconstruction of the property.
- Usability was evaluated with 17 participants, which is enough for a SUS benchmark but not a large-scale field study.

## Follow-up work

[KodiWise](https://github.com/bmitigoa/kodiwise) is the follow-up system. Its audit found that an earlier model's held-out R² of 0.77 fell to a negative R² on real user inputs, which led to a rebuilt pipeline built around user-verifiable inputs, with feature attributions and prediction ranges.

## Demo

AR demo video: [Google Drive](https://drive.google.com/file/d/1Xap3mb9hFyLIAl8zgXSye7Z7n4uJL5_4/view?usp=drive_link)

## Author

Baraka Mitigoa · [GitHub](https://github.com/bmitigoa) · [LinkedIn](https://www.linkedin.com/in/baraka-mitigoa-46b704238) · [ORCID 0009-0004-0349-2917](https://orcid.org/0009-0004-0349-2917)

Supervised by Prof. Bernard Shibwabo Kasamani, Strathmore University.
