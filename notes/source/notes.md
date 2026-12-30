# vince source build: raw notes (2026-12-28)

Nothing was synced or built. API checks prove only that branches, commits and linkfile sources exist.

## Requirements
- AOSP (page updated 2026-12-16): 400 GB disk (250 + 150), 64 GB RAM; 72 cores ~40 min, 6 cores ~6 h. https://source.android.com/docs/setup/start/requirements
- LineageOS wiki: 400 GB and 64 GB RAM for lineage-21 and up; ccache 25-50 GB (about 20 GB compressed). https://wiki.lineageos.org/devices/FP5/build/
- One unofficial 23.2 builder (2026-09-26): 200 GB source + 120 GB out + up to 50 GB ccache; 32 GB RAM + 32 GB swap; OOM at 28 GB + 8 GB swap; 2 h 51 min clean on 16 threads / 30 GB; 7 min warm. https://github.com/ishwarchandra-dev/lineage-23-amogus_doha
- pepito 23.2: ~350 GB, 32 GB RAM. https://github.com/solarkennedy/lineageos-pepito/blob/lineageos23.2/BUILD.md
- No measured figure found for depth=1 without .git. Own estimate 100-150 GB source, so 220-270 GB total.

## Colab
- FAQ: free at most 12 h, paid generally at most 12 h, Pro+ up to 24 h continuous with enough units; limits not published in full. SSH and web-UI-first use banned on free runtimes. Compiling is not named as banned. https://research.google.com/colaboratory/faq.html
- Secondary: free ~12.7 GB RAM, 2 vCPU, 60 GB disk (others say 70-100); high-RAM ~51 GB; one paid GPU user showed 235.7 GB total, 47.4 used. https://fastero.com/blog/colab-ram
- 16 threads x 2.85 h = 45.6 thread-hours; / 2 vCPU = ~23 h.

## Prices
- Hetzner page: CCX43 16 vCPU/64 GB/360 GB from EUR 0.3766/h; CCX53 32/128/600 from EUR 0.7267/h, excl. VAT. Limits apply to new customers. https://www.hetzner.com/cloud/general-purpose/ (a third-party table lists 0.4423 and 0.8550)
- DigitalOcean 16 vCPU/64 GB/200 GB $0.75/h; disk too small. https://www.digitalocean.com/pricing/droplets
- GitHub: 16-core larger runner $0.042/min, 64 GB, 600 GB; Team or Enterprise Cloud organizations only. Standard: 16 GB RAM, 14 GB disk. https://docs.github.com/en/billing/reference/actions-runner-pricing
- crave: https://github.com/sounddrill31/crave_aosp_builder says "Crave.io is no longer providing compute for AOSP" (archived). foss.crave.io did not respond. crave.io/open-source still lists LineageOS.


## Sources
- Base: https://github.com/Project-Nightcord/manifesto lineage-23.2 c0db5b0b0c
- mi8953/latest missing from imren0x/msm-4.19; device tree since 2026-08-18 needs vendor/akari.config, absent from Nightcord mi8953/latest and imren0x mi8953/cip137. It is present in the pinned commit dd9b202f76c4.
- Installed ROM kernel: 4.19.325-cip135-st19-perf-gdd9b202f76c4; commit is head of imren0x mika/personal.
- vince head 003f76ae inherits asterarium/vendor/extra/asterarium.mk; not found among public repos of imren0x or Project-Nightcord.
- Checked 2026-12-29: no path in vince.xml collides with LineageOS/android lineage-23.2; the build/make patch applies there; the framework matrix for target level 7 accepts Keymaster 3.0.
- Patch: build/make old-style kernel header patch, shipped in manifesto and as the single extra commit of Project-Nightcord/android_build. Mi-Thorium also ships a vibrator patch under lineage-23.x (need for vince not established).
- Project-Nightcord/vendor_extra branch 14 publishes releasekey.pk8, platform.pk8 and others. Its releasekey certificate SHA-256 6fc7faad8e39d525...8ab0 equals the otacert in the installed ROM zip. Private keys were not downloaded.
- LineageOS 23.2 security string bumped to 2026-12-01 on 2026-12-08 (android_vendor_lineage).
- Key change: https://wiki.lineageos.org/signing_builds (migration script, or repopick 471209, which Gerrit shows as ABANDONED).
- Vendor build.prop in the ROM: type=user, patch 2026-08-01.
