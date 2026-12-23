package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Activity;
import android.os.Build;
import android.util.Log;
import android.widget.Toast;

/**
 * Kunci perangkat: aplikasi ini HANYA untuk satu mesin saja.
 *
 * Mesin target (dari laporan Device Info HW):
 * - Manufacturer: Amlogic
 * - Model / Brand / Device / Board: p291
 * - Platform: amlogic, SoC S905 series, CPU Cortex-A53 (armv7l)
 * - Android 9 (API 28), ABI: armeabi-v7a (32-bit)
 * - GPU: Mali-450 MP2, RAM 1 GB, layar 720x1280
 *
 * Mesin lain (arm64-v8a, x86, Android di bawah 9, model lain) TIDAK didukung:
 * build dibatasi ke armeabi-v7a + minSdk 28 + flavor ststable saja
 * (lihat smarttubetv/build.gradle), dan runtime ditolak di sini.
 *
 * Untuk melonggarkan kunci, ubah konstanta di bawah ini.
 */
public final class DeviceLock {
    private static final String TAG = DeviceLock.class.getSimpleName();

    public static final String SUPPORTED_MANUFACTURER = "Amlogic";
    public static final String SUPPORTED_MODEL = "p291";
    public static final String SUPPORTED_DEVICE = "p291";
    public static final String SUPPORTED_BOARD = "p291";
    public static final String SUPPORTED_ABI = "armeabi-v7a";
    public static final int SUPPORTED_SDK_INT = 28; // Android 9

    private DeviceLock() {
    }

    /**
     * @return true hanya jika perangkat ini adalah Amlogic p291 (armeabi-v7a).
     */
    public static boolean isSupportedDevice() {
        // Manufacturer: Amlogic (laporan: Manufacturer = Amlogic)
        if (!containsIgnoreCase(Build.MANUFACTURER, SUPPORTED_MANUFACTURER)) {
            return false;
        }
        // Android minimal 9 (API 28). Build sudah memaksa minSdk 28;
        // ini pengaman tambahan bila APK dipasang paksa di bawah itu.
        if (Build.VERSION.SDK_INT < SUPPORTED_SDK_INT) {
            return false;
        }
        // ABI utama harus 32-bit armeabi-v7a (S905/Cortex-A53). Mesin 64-bit / x86 ditolak.
        if (!equalsIgnoreCase(getPrimaryAbi(), SUPPORTED_ABI)) {
            return false;
        }
        // Identitas mesin: laporan menunjuk Model/Brand/Device/Board = p291.
        // Cukup salah satu field yang cocok agar toleran terhadap variasi firmware
        // (kadang brand = p211 sementara model = p291, dst).
        return containsIgnoreCase(Build.MODEL, SUPPORTED_MODEL)
                || containsIgnoreCase(Build.BRAND, SUPPORTED_MODEL)
                || containsIgnoreCase(Build.DEVICE, SUPPORTED_DEVICE)
                || containsIgnoreCase(Build.BOARD, SUPPORTED_BOARD);
    }

    /**
     * Cek perangkat; jika bukan mesin yang didukung, tampilkan pesan lalu tutup activity.
     *
     * @return true jika perangkat didukung (lanjutkan), false jika ditolak (sudah finish).
     */
    public static boolean checkAndExit(Activity activity) {
        if (activity == null) {
            return isSupportedDevice();
        }
        if (isSupportedDevice()) {
            return true;
        }

        String info = currentDeviceInfo();
        Log.e(TAG, "Unsupported device, only " + SUPPORTED_MANUFACTURER + " " + SUPPORTED_MODEL
                + " is supported. Current: " + info);

        try {
            Toast.makeText(activity,
                    "Aplikasi ini hanya untuk Amlogic p291 (Android 9). Perangkat Anda: " + info,
                    Toast.LENGTH_LONG).show();
        } catch (Throwable e) {
            // abaikan: activity mungkin sudah finishing
        }

        activity.finish();
        return false;
    }

    public static String currentDeviceInfo() {
        return Build.MANUFACTURER + " " + Build.MODEL
                + " (device=" + Build.DEVICE + ", board=" + Build.BOARD
                + ", abi=" + getPrimaryAbi()
                + ", sdk=" + Build.VERSION.SDK_INT + ")";
    }

    private static String getPrimaryAbi() {
        if (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0) {
            return Build.SUPPORTED_ABIS[0];
        }
        return Build.CPU_ABI;
    }

    private static boolean equalsIgnoreCase(String a, String b) {
        return a != null && a.equalsIgnoreCase(b);
    }

    private static boolean containsIgnoreCase(String value, String needle) {
        return value != null && needle != null && value.toLowerCase().contains(needle.toLowerCase());
    }
}
