package org.khmerkb.core

/** Golden strings from the brief, with their expected cluster split. */
object Golden {
    const val STREI = "ស្ត្រី"
    const val KINGDOM = "ព្រះរាជាណាចក្រកម្ពុជា"
    const val KSATRA = "ក្សត្រ"
    const val SUOSDEI = "សួស្តី"
    const val YEAR_2022 = "ឆ្នាំ២០២២"

    val clusters: Map<String, List<String>> = mapOf(
        STREI to listOf("ស្ត្រី"),
        KINGDOM to listOf("ព្រះ", "រា", "ជា", "ណា", "ច", "ក្រ", "ក", "ម្ពុ", "ជា"),
        KSATRA to listOf("ក្ស", "ត្រ"),
        SUOSDEI to listOf("សួ", "ស្តី"),
        YEAR_2022 to listOf("ឆ្នាំ", "២", "០", "២", "២"),
    )
}
