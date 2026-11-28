# RentAR: Machine Learning and Augmented Reality for Rental Housing in Nairobi

Supporting materials for my MSc dissertation at Strathmore University: an Android application that predicts a fair rent for a Nairobi listing and lets users preview the property in augmented reality.

## Publication

Mitigoa, B. and Shibwabo Kasamani, B. **A LightGBM and Augmented Reality-Based Model for Rental Housing Price Prediction and Visualisation.** Accepted for oral presentation at the African Smart Cities and Innovation Congress (ASCIC 2026); forthcoming in Springer *Lecture Notes in Networks and Systems*.

Author version: [`paper/`](paper/A_LightGBM_and_Augmented_Reality-Based_Model_for_Rental_Housing_Price_Prediction_and_Visualisation.pdf). The final Springer version will be linked here once it is released.

## Overview

- **Rent prediction:** a log-target LightGBM regressor trained on 580 verified Nairobi rental listings (stratified 80:20 split, 5-fold cross-validation), compared against Ridge regression, Random Forest and XGBoost baselines. On the held-out test set: **R² = 0.724, MAPE = 25.3%**. The rent bands are indicative guidance, not exact valuations.
- **Listing classification:** the app compares the quoted rent with the predicted rent and labels each listing LOW, FAIR or HIGH.
- **AR visualisation:** a Google ARCore module detects surfaces and anchors a two-dimensional panel with the listing's images and rent details in the user's physical space.
- **Backend:** Firebase (Firestore, Auth, Storage) holds listings, authentication and media; a cloud-hosted prediction API serves the model.
- **Evaluation:** mean prediction latency of 1.86 s; System Usability Scale score of **84.12** with 17 participants; all functional test cases passed.

## Repository structure

| Path | Contents |
|---|---|
| `paper/` | Author version of the conference paper |
| `android-app/` | Kotlin Android client (ARCore, Firebase, prediction API client) |
| `A Machine Learning-based Mobile Application ... in Nairobi .pdf` | MSc dissertation |
| `SUS 1-17 .pdf` | Completed System Usability Scale questionnaires |

## Tech stack

| Layer | Tools |
|---|---|
| AR / spatial | Google ARCore SDK: plane detection, motion tracking, spatial anchoring |
| Mobile app | Kotlin, Android Studio |
| Machine learning | Python, LightGBM, scikit-learn, Pandas, NumPy |
| Backend | Firebase Firestore, Auth, Storage; cloud prediction API |
| Validation | System Usability Scale (SUS) |

## Getting started

1. Clone the repo and open `android-app/` in Android Studio.
2. Create your own Firebase project, download `google-services.json`, and place it in `android-app/app/` (use `app/google-services.json.example` as a reference for the expected structure; the real config file is intentionally excluded from this repo).
3. Sync Gradle and run on an ARCore-supported device.

## Demo

AR demo video: [Google Drive](https://drive.google.com/file/d/1Xap3mb9hFyLIAl8zgXSye7Z7n4uJL5_4/view?usp=drive_link)

## Follow-up work

[KodiWise](https://github.com/bmitigoa/kodiwise) is the follow-up system. Its audit found that an earlier model's held-out R² of 0.77 fell to a negative R² on real user inputs, which led to a rebuilt, user-verifiable pipeline.

## Author

Baraka Mitigoa · [GitHub](https://github.com/bmitigoa) · [LinkedIn](https://www.linkedin.com/in/baraka-mitigoa-46b704238) · [ORCID 0009-0004-0349-2917](https://orcid.org/0009-0004-0349-2917)
