package maryino.district.netscan.models

data class OpenPort(
    val port: Int,
    val service: String,
    val banner: String? = null
)
