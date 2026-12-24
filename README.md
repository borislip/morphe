# 👋🧩 Morphe Patches template

Template repository for Morphe Patches.

## ❓ About

Patches for apps I like.

<!-- TODO: Update this about section with a brief introduction/summary about this repo and what it offers. -->

### How to use these patches

Click the button below, or manually add this repo url to Morphe Manager: https://github.com/borislip/morphe

<a href="https://morphe.software/add-source?github=borislip/morphe">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

## 🩹 Patches list

<!-- PATCHES_START -->
> **[v1.0.0-dev.10](https://github.com/borislip/morphe/releases/tag/v1.0.0-dev.10)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`dev`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**3 patches** across **2 apps**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**ABC 7 New York**](PATCHES.md#abc-7-new-york-comabclocalwabcnews) | 1 | `11.13.0` | [`com.abclocal.wabc.news`](https://play.google.com/store/apps/details?id=com.abclocal.wabc.news) |
| 2 | [**Firsty**](PATCHES.md#firsty-comfirstyapp) | 1 | `1.8.34` | [`com.firsty.app`](https://play.google.com/store/apps/details?id=com.firsty.app) |
| 3 | [**Universal**](PATCHES.md#universal) | 1 | — | — |
<!-- PATCHES_END -->

### 🛠️ Building locally

- Run `./gradlew buildAndroid`
- The built patches .mpp file is found in `patches/build/libs/patches-*.mpp`
- Patch the mpp file using [Morphe-Desktop](https://github.com/MorpheApp/morphe-desktop)
  like any other patch bundle.

See the [Morphe documentation](https://github.com/MorpheApp/morphe-documentation) for more information.

## 📜 License

UserXYZ Patches are licensed under the [GNU General Public License v3.0](LICENSE)
