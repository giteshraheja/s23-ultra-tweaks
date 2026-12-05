@echo off
setlocal

REM Always run from script directory
cd /d "%~dp0"

REM Enable ANSI colors (Windows 10+)
for /F %%a in ('echo prompt $E ^| cmd') do set "ESC=%%a"

title thanases samsung Unified Optimizer V3
color 0A
cls

echo.
echo ====================================================================
echo        thanases oneui8.5 Unified Optimizer SAFE (V3)
echo ====================================================================
echo.
echo Combines Debloat, Idle Drain Fixes, and Safe Features
echo (Wallpaper + AOD Safely Kept Intact)
echo.

if not exist "adb.exe" (
    echo %ESC%[91mERROR: adb.exe not found in:%ESC%[0m
    echo %CD%
    echo.
    echo Fix:
    echo - Place this .bat inside the platform-tools folder
    echo - OR place adb.exe next to this script
    echo.
    pause
    exit /b 1
)

echo [*] ADB found. Starting server...
adb kill-server >nul 2>&1
adb start-server >nul 2>&1

echo.
echo [*] Checking for connected device...
adb wait-for-device
adb devices | findstr /R /C:"device$" >nul
if errorlevel 1 (
    echo.
    echo %ESC%[91mERROR: No authorized device detected!%ESC%[0m
    echo.
    adb devices
    echo.
    echo Fixes:
    echo - Enable USB debugging
    echo - Accept RSA prompt on phone
    echo - Reconnect USB cable
    echo.
    pause
    exit /b 1
)

echo %ESC%[32m[*] Device connected!%ESC%[0m


REM =====================================================
REM 1. CACHE & BATTERY SETTINGS (thanases core)
REM =====================================================
echo.
echo [*] Resetting package compiler cache (this takes a moment)...
adb shell cmd package compile --reset -a >nul 2>&1


REM =====================================================
REM 2. BACKGROUND RESTRICTIONS & APPOPS
REM =====================================================
echo.
echo [*] Restricting Background Execution and Wakelocks...

REM Google Telemetry Services Disable
adb shell pm disable-user --user 0 com.google.android.feedback >nul 2>&1
adb shell pm disable-user --user 0 com.google.android.apps.wellbeing >nul 2>&1
adb shell pm disable-user --user 0 com.google.android.nearby >nul 2>&1

REM App Restrictions (Social) - Hiding errors if apps are not installed
adb shell cmd appops set com.instagram.android RUN_IN_BACKGROUND ignore >nul 2>&1
adb shell cmd appops set com.instagram.android RUN_ANY_IN_BACKGROUND ignore >nul 2>&1
adb shell cmd appops set com.instagram.android WAKE_LOCK ignore >nul 2>&1

adb shell cmd appops set org.telegram.messenger RUN_IN_BACKGROUND ignore >nul 2>&1
adb shell cmd appops set org.telegram.messenger RUN_ANY_IN_BACKGROUND ignore >nul 2>&1
adb shell cmd appops set org.telegram.messenger WAKE_LOCK ignore >nul 2>&1

echo %ESC%[32m[*] Restrictions applied safely.%ESC%[0m


REM =====================================================
REM 3. MASS DEBLOAT (Combined & Deduplicated List)
REM =====================================================
echo.
echo [*] Starting master uninstallation...
echo.

for %%p in (
    com.agoda.mobile.consumer
    com.amazon.appmanager
    com.amazon.mShop.android.shopping
    com.android.adservices.api
    com.android.angle
    com.android.appsearch.apk
    com.android.apps.tag
    com.android.avatarpicker
    com.android.backupconfirm
    com.android.bips
    com.android.bookmarkprovider
    com.android.calculator2
    com.android.calllogbackup
    com.android.camera2
    com.android.dreams.phototable
    com.android.egg
    com.android.email
    com.android.federatedcompute.services
    com.android.gallery3d
    com.android.health.connect.backuprestore
    com.android.healthconnect.controller
    com.android.hotwordenrollment.okgoogle
    com.android.hotwordenrollment.xgoogle
    com.android.ondevicepersonalization.services.OnDevicePersonalizationApplication
    com.android.providers.contactkeys
    com.android.providers.partnerbookmarks
    com.android.stk
    com.android.traceur
    com.android.wallpaper.livepicker
    com.att.dh
    com.att.dtv.shaderemote
    com.att.myWireless
    com.att.tv
    com.aura.oobe.samsung
    com.caf.fmradio
    com.duckduckgo.mobile.android
    com.facebook.appmanager
    com.facebook.katana
    com.facebook.services
    com.facebook.system
    com.google.android.accessibility.soundamplifier
    com.google.android.accessibility.switchaccess
    com.google.android.aicore
    com.google.android.apps.adm
    com.google.android.apps.aiwallpapers
    com.google.android.apps.bard
    com.google.android.apps.books
    com.google.android.apps.chromecast.app
    com.google.android.apps.credentialmanager
    com.google.android.apps.docs.editors.sheets
    com.google.android.apps.docs.editors.slides
    com.google.android.apps.dreamliner
    com.google.android.apps.emojiwallpaper
    com.google.android.apps.fitness
    com.google.android.apps.magazines
    com.google.android.apps.nbu.files
    com.google.android.apps.pixel.subzero
    com.google.android.apps.pixel.support
    com.google.android.apps.podcasts
    com.google.android.apps.restore
    com.google.android.apps.subscriptions.red
    com.google.android.apps.tachyon
    com.google.android.apps.turbo
    com.google.android.apps.walletnfcrel
    com.google.android.apps.wallpaper.pixel
    com.google.android.apps.weather
    com.google.android.apps.wellbeing
    com.google.android.apps.work.clouddpc
    com.google.android.as
    com.google.android.as.oss
    com.google.android.calendar
    com.google.android.configupdater
    com.google.android.contactkeys
    com.google.android.feedback
    com.google.android.markup
    com.google.android.marvin.talkback
    com.google.android.partnersetup
    com.google.android.pcs
    com.google.android.safetycenter.resources
    com.google.android.safetycore
    com.google.android.syncadapters.calendar
    com.google.android.tag
    com.google.android.turboadapter
    com.google.android.verifier
    com.google.android.videos
    com.google.android.wallpaper.effects
    com.google.ar.core
    com.google.ar.lens
    com.google.assistant.hubui
    com.google.audio.hearing.visualization.accessibility.scribe
    com.google.pixel.livewallpaper
    com.lazada.android
    com.linkedin.android
    com.microsoft.appmanager
    com.microsoft.deviceintegrationservice
    com.microsoft.office.excel
    com.microsoft.office.outlook
    com.microsoft.office.powerpoint
    com.microsoft.office.word
    com.microsoft.skydrive
    com.microsoftsdk.crossdeviceservicebroker
    com.moomoo.trade
    com.netflix.mediaclient
    com.netflix.partner.activation
    com.opera.app.news
    com.opera.branding
    com.opera.branding.news
    com.opera.mini.native
    com.opera.preinstall
    com.samsung.android.app.camera.sticker.stamp.preload
    com.samsung.android.app.omcagent
    com.samsung.android.app.spage
    com.samsung.android.app.watchmanagerstub
    com.samsung.android.ardrawing
    com.samsung.android.aremoji
    com.samsung.android.aremojieditor
    com.samsung.android.beaconmanager
    com.samsung.android.coldwalletservice
    com.samsung.android.ipsgeofence
    com.samsung.android.kidsinstaller
    com.samsung.android.oneconnect
    com.samsung.android.sdk.handwriting
    com.samsung.android.svoiceime
    com.samsung.android.visionintelligence
    com.samsung.attvvm
    com.samsung.ecomm.global
    com.samsung.vvm
    com.sec.android.app.chromecustomizations
    com.sec.android.app.dexonpc
    com.sec.android.app.kidshome
    com.sec.android.app.sbrowser
    com.sec.android.mimage.avatarstickers
    com.shopee.sg
    com.simplemobiletools.calendar.pro
    com.ss.android.ugc.trill
    com.stevesoltys.seedvault
    com.voltage.flash
    cn.wps.moffice_eng
    de.axelspringer.yana.zeropage
    io.chaldeaprjkt.gamespace
    org.eu.droid_ng.jellyfish
    org.omnirom.logcat
    org.omnirom.omnijaws
) do (
    adb shell pm uninstall -k --user 0 %%p >nul 2>&1
    if not errorlevel 1 (
        echo %ESC%[32m [SUCCESS] %%p%ESC%[0m
    ) else (
        echo %ESC%[90m [SKIPPED] %%p%ESC%[0m
    )
)

REM =====================================================
REM 4. SAMSUNG MODES AND ROUTINES REPAIR TOOL
REM =====================================================
echo.
echo ======================================
echo Samsung Modes, Bixby, and Routines Repair Tool
echo ======================================
echo.
echo [*] Restoring and Enabling Core Packages...

for %%r in (
    com.samsung.android.bixby.agent
    com.samsung.android.bixby.es.globalaction
    com.samsung.android.bixbyvision.framework
    com.samsung.android.bixby.wakeup
    com.samsung.android.bixby.plmsync
    com.samsung.android.bixby.voiceinput
    com.samsung.android.bixby.agent.dummy
    com.samsung.android.app.settings.bixby
    com.samsung.android.bixby.service
    com.samsung.android.app.routines
    com.samsung.android.mcfserver
    com.samsung.android.app.routinesplus
) do (
    adb shell cmd package install-existing --user 0 %%r >nul 2>&1
    adb shell pm enable --user 0 %%r >nul 2>&1
    echo %ESC%[36m [RESTORED] %%r%ESC%[0m
)

echo.
echo [*] Checking final status...
adb shell pm list packages | findstr routines
adb shell pm list packages | findstr bixby

REM =====================================================
REM 5. FINALIZE & REBOOT
REM =====================================================
echo.
echo [*] Running optimization job...
adb shell cmd package bg-dexopt-job >nul 2>&1

echo.
echo ====================================================================
echo                 OPTIMIZATION COMPLETE
echo ====================================================================
echo.
echo SAFE CONFIGURATION INCLUDED:
echo - Core system apps intact (No AOD/Wallpaper crashes)
echo - Aggressive Idle Battery Drain prevented (GMS left alone)
echo.
echo Recommended: Reboot your device now to apply changes cleanly.
echo.
echo Rebooting phone in 10 seconds...
timeout /t 10

adb reboot

echo.
echo %ESC%[32m[*] Optimization and Debloat Complete!%ESC%[0m
pause