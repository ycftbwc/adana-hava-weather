# Adana Hava — Hyperlocal Adana Weather & AI Meteorologist

An Android (Jetpack Compose / Material 3) weather app built specifically for **Adana, Türkiye** — including hybrid boundary zones between **Seyhan & Çukurova** (Barajyolu, Turgut Özal, Mahfesığmaz, Tellidere), **Çukurova–Sarıçam** (Balcalı / ÇÜ Campus), and **Sarıçam** foothills.

## Why Generic Weather Apps Miss Adana Microclimates
Between flat central Seyhan (20 m) and elevated, dam-adjacent Çukurova (165 m) or Sarıçam (80 m), live temperature routinely differs by **1.5–2.5 °C** and humidity by **10–15%**. Standard apps snap to a single coarse grid point or airport station.

**Adana Hava** solves this with:
- **Hybrid Station Microclimate Interpolation**: Polls live physical MGM stations across the Adana Basin (`Seyhan`, `Çukurova`, `Sarıçam`, `Yüreğir`, `Şakirpaşa Airport`, `İncirlik`, `Karaisalı`, `Karataş`, `Kozan`, `Ceyhan`) and blends them using inverse-distance + elevation-similarity weighting, humidity-aware environmental lapse rates, nocturnal inversion detection, Magnus dew-point conservation, and circular $(u, v)$ wind vector averaging.
- **Adaptive Multi-Model Consensus & Bias Calibration**: Combines **UK Met Office 10 km (`ukmo_global_deterministic_10km`)**, **DWD ICON-EU 7 km (`icon_eu`)**, **Météo-France ARPEGE Europe (`meteofrance_arpege_europe`)**, **ECMWF AIFS (AI)**, **ECMWF IFS HRES 9 km**, **JMA Seamless**, **AccuWeather** (`120h` hourly / `15d` daily via Breezy Weather's public Enterprise API key + optional override), **MGM Türkiye**, **MET Norway (`api.met.no` with terrain altitude)**, and **NOAA GFS** — dynamically scored at runtime against live MGM stations and blended with exponentially decaying multi-variable bias calibration and thermodynamic consistency, plus **Open-Meteo Ensemble P10–P90** uncertainty bands.
- **Maximum Atmospheric & Environmental Detail**:
  - 14-day daily + 48h/14d hourly forecasts, CAPE / Lifted Index / CIN convective storm indices, freezing level, 80 m & 120 m wind shear, low/mid/high cloud layers, shortwave/direct/diffuse solar radiation, ET₀ evapotranspiration, soil temperature & moisture, and VPD.
  - **Air Quality & Saharan Dust Monitor**: European & US AQI, PM2.5, PM10, Saharan/Syrian dust ($\mu\text{g/m}^3$), O₃, NO₂, SO₂, CO, NH₃, UV index, and Çukurova pollen levels (olive, grass, birch, alder, mugwort, ragweed).
  - **Live Aviation METAR & TAF**: Decoded & raw reports for **LTAF (Adana Şakirpaşa)** and **LTAG (İncirlik)**.
  - **Adana Basin Station Matrix**: Side-by-side live comparison of all Adana MGM stations with tap-to-inspect microclimate blending, plus **MGM Climate Normals** (historical daily average and record high/low temperatures).
- **BYOK Gemini Weather AI Agent**: Bring your own Gemini API key (`aistudio.google.com`, default model `gemini-3.5-flash-lite`, stored locally on-device) to ask Adana-specific weather questions, compare model disagreements, and get forecast reasoning backed by all live stations and NWP feeds.

## Building APKs
GitHub Actions automatically runs unit tests (`gradle testDebugUnitTest`) and builds both `app-debug.apk` and `app-release.apk` on every push to `main`.
