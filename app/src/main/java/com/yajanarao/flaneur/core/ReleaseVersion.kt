package com.yajanarao.flaneur.core

fun releaseCode(tag: String): Int? {
    if (!Regex("""v[1-9]\d{0,2}\.(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})""").matches(tag)) return null
    return tag.drop(1).split('.').fold(0) { code, part -> code * 1000 + part.toInt() }
}
