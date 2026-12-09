package com.example.phonenet_mobile.vpn

import java.io.File

object HevConfiguration {
    fun writeTo(file: File): File {
        file.writeText(VpnTestConfiguration.hevConfiguration(), Charsets.UTF_8)
        return file
    }
}