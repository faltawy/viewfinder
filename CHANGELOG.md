# Changelog

Written by release-please from the Conventional Commits on `dev` (see [docs/RELEASING.md](docs/RELEASING.md)). Edit the release PR, not this file, to change a release's notes.

## [0.4.0](https://github.com/faltawy/viewfinder/compare/v0.3.0...v0.4.0) (2026-12-26)


### Added

* compare background blur by taking the same picture at two apertures ([e23747e](https://github.com/faltawy/viewfinder/commit/e23747e7736680c03bc4c2956193593f3b7aaa4c))

## [0.3.0](https://github.com/faltawy/viewfinder/compare/v0.2.1...v0.3.0) (2026-12-26)


### Added

* continue saves cut short by a lost connection or a closed app ([c851c27](https://github.com/faltawy/viewfinder/commit/c851c2788c357bf3a328ff8bfc86aba1fc0a6a27))
* point out settings that aren't as usual and put them back in one tap ([c851c27](https://github.com/faltawy/viewfinder/commit/c851c2788c357bf3a328ff8bfc86aba1fc0a6a27))

## [0.2.1](https://github.com/faltawy/viewfinder/compare/v0.2.0...v0.2.1) (2026-12-26)


### Fixed

* leave a photo out of a share when its location can't be removed for certain ([4e25761](https://github.com/faltawy/viewfinder/commit/4e25761fc4c441954f67b029b0e810ceff3a0305))
* never delete a RAW that only shares its name with the JPEG ([4e25761](https://github.com/faltawy/viewfinder/commit/4e25761fc4c441954f67b029b0e810ceff3a0305))
* only confirm focus where the camera really focused ([4e25761](https://github.com/faltawy/viewfinder/commit/4e25761fc4c441954f67b029b0e810ceff3a0305))
* say when live view has stopped instead of leaving the last frame up ([4e25761](https://github.com/faltawy/viewfinder/commit/4e25761fc4c441954f67b029b0e810ceff3a0305))
* show a photo as unsaved again once its copy is deleted from the phone ([4e25761](https://github.com/faltawy/viewfinder/commit/4e25761fc4c441954f67b029b0e810ceff3a0305))

## [0.2.0](https://github.com/faltawy/viewfinder/compare/v0.1.1...v0.2.0) (2026-12-25)


### Added

* add the phone's location to photos shot while connected ([bf2e777](https://github.com/faltawy/viewfinder/commit/bf2e777a21b4005366ca083b3e8a98d3238d5016))
* keep saving when the app isn't on screen ([bf2e777](https://github.com/faltawy/viewfinder/commit/bf2e777a21b4005366ca083b3e8a98d3238d5016))

## [0.1.1](https://github.com/faltawy/viewfinder/compare/v0.1.0...v0.1.1) (2026-12-25)


### Fixed

* keep Save on one line when selecting photos ([da6132b](https://github.com/faltawy/viewfinder/commit/da6132b70643b5568e086b192be777b673cd2464))
* notice when the phone's Wi-Fi is off ([3130ced](https://github.com/faltawy/viewfinder/commit/3130cedc4ffd9ca4e9e502944e01530b8f0dbdd2))

## [0.1.0](https://github.com/faltawy/viewfinder/releases/tag/v0.1.0) (2026-11-21)

First release.

### Added

* Joining the camera's Wi-Fi from the app, reconnecting to the last camera on launch, and a Quick Settings tile that opens the remote.
* Gallery of the photos on the card, with full-size JPEG and NEF saving.
* Sharing as the original files, JPEG, HEIF or WebP copies (size, crop, optional photo card), a ZIP or a contact-sheet PDF, with location removal.
* Remote: live view, shooting with or without autofocus, touch and manual focus, bulb, movies and exposure settings.
* Property inspector with readable names and values.
* Learn: lessons on aperture, shutter speed, ISO, exposure, white balance and framing, "Explain a photo", and a Recipes chapter with before/after previews.
