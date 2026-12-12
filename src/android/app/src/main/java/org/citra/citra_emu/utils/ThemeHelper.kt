// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv3 or any later version
// Refer to the LICENSE.txt file included.

package org.citra.citra_emu.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

object ThemeHelper {
    private var cachedZipEntries: Map<String, ByteArray>? = null
    private var zipCacheLoaded = false

    private val overlayNameAliases: Map<String, List<String>> = mapOf(
        "button_a" to listOf("button_a.png", "a.png"),
        "button_a_pressed" to listOf("button_a_pressed.png", "a_pressed.png"),
        "button_b" to listOf("button_b.png", "b.png"),
        "button_b_pressed" to listOf("button_b_pressed.png", "b_pressed.png"),
        "button_x" to listOf("button_x.png", "x.png"),
        "button_x_pressed" to listOf("button_x_pressed.png", "x_pressed.png"),
        "button_y" to listOf("button_y.png", "y.png"),
        "button_y_pressed" to listOf("button_y_pressed.png", "y_pressed.png"),
        "button_l" to listOf("button_l.png", "l.png"),
        "button_l_pressed" to listOf("button_l_pressed.png", "l_pressed.png"),
        "button_r" to listOf("button_r.png", "r.png"),
        "button_r_pressed" to listOf("button_r_pressed.png", "r_pressed.png"),
        "button_zl" to listOf("button_zl.png", "zl.png"),
        "button_zl_pressed" to listOf("button_zl_pressed.png", "zl_pressed.png"),
        "button_zr" to listOf("button_zr.png", "zr.png"),
        "button_zr_pressed" to listOf("button_zr_pressed.png", "zr_pressed.png"),
        "button_start" to listOf("button_start.png", "start.png"),
        "button_start_pressed" to listOf("button_start_pressed.png", "start_pressed.png"),
        "button_select" to listOf("button_select.png", "select.png"),
        "button_select_pressed" to listOf("button_select_pressed.png", "select_pressed.png"),
        "button_home" to listOf("button_home.png", "home.png"),
        "button_home_pressed" to listOf("button_home_pressed.png", "home_pressed.png"),
        "dpad" to listOf("dpad.png"),
        "dpad_pressed_one_direction" to listOf("dpad_pressed_one_direction.png", "dpad_pressed_one.png"),
        "dpad_pressed_two_directions" to listOf("dpad_pressed_two_directions.png", "dpad_pressed_two.png"),
        "stick_main_range" to listOf("stick_main_range.png", "joystick_range.png"),
        "stick_main" to listOf("stick_main.png", "joystick.png"),
        "stick_main_pressed" to listOf("stick_main_pressed.png", "joystick_pressed.png"),
        "stick_c_range" to listOf("stick_c_range.png", "c_stick_range.png"),
        "stick_c" to listOf("stick_c.png", "c_stick.png"),
        "stick_c_pressed" to listOf("stick_c_pressed.png", "c_stick_pressed.png"),
        "button_swap" to listOf("button_swap.png"),
        "button_swap_pressed" to listOf("button_swap_pressed.png"),
        "button_turbo" to listOf("button_turbo.png"),
        "button_turbo_pressed" to listOf("button_turbo_pressed.png"),
        "button_combo" to listOf("button_combo.png"),
        "button_combo_pressed" to listOf("button_combo_pressed.png")
    )

    fun clearCache() {
        cachedZipEntries = null
        zipCacheLoaded = false
    }

    fun loadBezelBitmap(context: Context, isPortrait: Boolean): Bitmap? {
        val candidates = if (isPortrait) {
            listOf("bg_portrait.png", "bg_portrait.jpg")
        } else {
            listOf("bg_landscape.png", "bg_landscape.jpg")
        }
        for (name in candidates) {
            val raw = decodeThemeBitmap(context, name) ?: continue
            return if (raw.hasAlpha()) raw else keyOutPureBlack(raw)
        }
        return null
    }

    fun loadOverlayBitmap(context: Context, drawableId: Int): Bitmap? {
        val entryName = try {
            context.resources.getResourceEntryName(drawableId)
        } catch (_: Exception) {
            return null
        }
        val candidates = overlayNameAliases[entryName] ?: listOf("$entryName.png")
        for (name in candidates) {
            val bitmap = decodeThemeBitmap(context, name)
            if (bitmap != null) {
                return bitmap
            }
        }
        return null
    }

    private fun decodeThemeBitmap(context: Context, filename: String): Bitmap? {
        openThemeStream(context, filename)?.use { stream ->
            return BitmapFactory.decodeStream(stream)
        }
        val zipBytes = getZipEntries(context)[filename.lowercase()] ?: return null
        return BitmapFactory.decodeByteArray(zipBytes, 0, zipBytes.size)
    }

    private fun openThemeStream(context: Context, filename: String): InputStream? {
        val userDir = DirectoryInitialization.userDirectory ?: return null
        return try {
            if (userDir.startsWith("content://")) {
                val root = DocumentFile.fromTreeUri(context, Uri.parse(userDir)) ?: return null
                val themeDir = root.findFile("theme") ?: return null
                val file = themeDir.findFile(filename) ?: return null
                context.contentResolver.openInputStream(file.uri)
            } else {
                val file = File(File(userDir, "theme"), filename)
                if (file.isFile) FileInputStream(file) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getZipEntries(context: Context): Map<String, ByteArray> {
        if (zipCacheLoaded) {
            return cachedZipEntries ?: emptyMap()
        }
        zipCacheLoaded = true
        val stream = openThemeStream(context, "default.zip") ?: return emptyMap()
        val entries = HashMap<String, ByteArray>()
        try {
            ZipInputStream(stream.buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val baseName = entry.name.substringAfterLast('/').lowercase()
                        if (baseName.endsWith(".png") || baseName.endsWith(".jpg")) {
                            entries[baseName] = zis.readBytes()
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (_: Exception) {
            // Ignore malformed theme zip
        }
        cachedZipEntries = entries
        return entries
    }

    private fun keyOutPureBlack(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            if (r <= 8 && g <= 8 && b <= 8) {
                pixels[i] = 0x00000000
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (out !== src) {
            src.recycle()
        }
        return out
    }
}
