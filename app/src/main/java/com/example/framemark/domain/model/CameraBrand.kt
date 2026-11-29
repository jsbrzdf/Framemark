package com.example.framemark.domain.model

import java.util.Locale

enum class CameraBrand(val label: String) {
    Lumix("LUMIX"),
    Samsung("三星"),
    Xiaomi("小米"),
}

enum class BrandLogoSelection(val label: String) {
    Auto("自动"),
    Lumix("LUMIX"),
    Samsung("三星"),
    Xiaomi("小米"),
}

object CameraBrandMatcher {
    fun detect(exif: PhotoExifData?): CameraBrand? {
        if (exif == null) return null
        return detect(exif.make, exif.model)
    }

    fun detect(make: String?, model: String?): CameraBrand? {
        val makeLower = make?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val modelLower = model?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (makeLower.isEmpty() && modelLower.isEmpty()) return null

        if (isLumix(makeLower, modelLower)) return CameraBrand.Lumix
        if (isSamsung(makeLower, modelLower)) return CameraBrand.Samsung
        if (isXiaomi(makeLower, modelLower)) return CameraBrand.Xiaomi
        return null
    }

    fun resolve(selection: BrandLogoSelection, exif: PhotoExifData?): CameraBrand? {
        return when (selection) {
            BrandLogoSelection.Auto -> detect(exif)
            BrandLogoSelection.Lumix -> CameraBrand.Lumix
            BrandLogoSelection.Samsung -> CameraBrand.Samsung
            BrandLogoSelection.Xiaomi -> CameraBrand.Xiaomi
        }
    }

    private fun isLumix(make: String, model: String): Boolean {
        if (make.contains("panasonic") || make.contains("lumix") || make.contains("matsushita")) {
            return true
        }
        return model.contains("lumix") ||
            model.startsWith("dc-") ||
            model.startsWith("dmc-") ||
            model.contains("s5m2")
    }

    private fun isSamsung(make: String, model: String): Boolean {
        if (make.contains("samsung")) return true
        return model.contains("samsung") ||
            model.contains("galaxy") ||
            model.startsWith("sm-") ||
            model.startsWith("gt-")
    }

    private fun isXiaomi(make: String, model: String): Boolean {
        if (make.contains("xiaomi") ||
            make.contains("redmi") ||
            make.contains("poco") ||
            make.contains("blackshark")
        ) {
            return true
        }
        return model.contains("xiaomi") ||
            model.contains("redmi") ||
            model.contains("poco") ||
            model.startsWith("mi ") ||
            model.startsWith("mix ")
    }
}
