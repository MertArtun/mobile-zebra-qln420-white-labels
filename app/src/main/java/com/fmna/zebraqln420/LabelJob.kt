package com.fmna.zebraqln420

data class LabelJob(
    val boxId: String,
    val url: String,
    val carrier: String? = null,
    val pageIndex: Int? = null,
    val stampBoxId: Boolean = true,
    val warehouseId: Int? = null,
    val orderId: String? = null
)
