package com.joaquimcolacilli.atril.core.model

import java.net.URLDecoder

data class PairingLink(
    val hostId: String,
    val name: String,
    val code: String,
    val port: Int,
    val addresses: List<String>,
) {
    companion object {
        private const val PREFIX = "atril://pair?"
        private val hostIdFormat = Regex("^h_[a-f0-9]{16}$")
        private val codeFormat = Regex("^[0-9]{6}$")

        fun parse(uri: String): PairingLink? {
            if (!uri.startsWith(PREFIX)) return null
            val values = mutableMapOf<String, String>()
            val addresses = mutableListOf<String>()
            for (pair in uri.removePrefix(PREFIX).split('&').filter { it.isNotEmpty() }) {
                val separator = pair.indexOf('=')
                if (separator <= 0) return null
                val key = pair.substring(0, separator)
                val value = decode(pair.substring(separator + 1)) ?: return null
                if (key == "ip") addresses += value else values[key] = value
            }

            val hostId = values["id"]
            val name = values["name"]
            val code = values["code"]
            val port = values["port"]?.toIntOrNull()
            val valid =
                values["v"] == "1" &&
                    hostId != null && hostIdFormat.matches(hostId) &&
                    !name.isNullOrBlank() &&
                    code != null && codeFormat.matches(code) &&
                    port != null && port in 1..65535 &&
                    addresses.isNotEmpty() && addresses.all(HostAddress::isIpv4)
            return if (valid) PairingLink(hostId, name, code, port, addresses) else null
        }

        private fun decode(value: String): String? =
            runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrNull()
    }
}

data class HostAddress(
    val ip: String,
    val port: Int,
) {
    companion object {
        const val DEFAULT_PORT = 47900

        fun parse(text: String): HostAddress? {
            val trimmed = text.trim()
            val separator = trimmed.indexOf(':')
            val ip = if (separator < 0) trimmed else trimmed.substring(0, separator)
            val port =
                if (separator <
                    0
                ) {
                    DEFAULT_PORT
                } else {
                    trimmed.substring(separator + 1).toIntOrNull() ?: return null
                }
            if (!isIpv4(ip) || port !in 1..65535) return null
            return HostAddress(ip, port)
        }

        fun isIpv4(ip: String): Boolean {
            val parts = ip.split('.')
            return parts.size == 4 &&
                parts.all { part ->
                    part.isNotEmpty() && part.length <= 3 && part.all(Char::isDigit) &&
                        (part.length == 1 || part[0] != '0') &&
                        part.toInt() in 0..255
                }
        }

        fun isPrivate(ip: String): Boolean {
            if (!isIpv4(ip)) return false
            val (first, second) = ip.split('.').map(String::toInt)
            return first == 10 ||
                first == 127 ||
                (first == 172 && second in 16..31) ||
                (first == 192 && second == 168) ||
                (first == 169 && second == 254)
        }
    }
}
