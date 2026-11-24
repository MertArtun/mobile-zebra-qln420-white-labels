package com.fmna.zebraqln420

data class MobileModule(
    val id: String,
    val title: String,
    val subtitle: String,
    val endpoint: String? = null,
    val searchEndpoint: ((String, Int) -> String)? = null,
    val preferredFields: List<String> = emptyList(),
    val adminOnly: Boolean = false
)

object MobileModules {
    val dashboard = MobileModule("dashboard", "Genel Bakış", "Depo özeti")
    val printer = MobileModule("printer", "Zebra Yazıcı", "Bluetooth bağlantısı ve etiket")
    val addPackage = MobileModule("san-antonio", "Paket Ekle", "San Antonio inbound paket girişi")
    val autoFsPackage = MobileModule("auto-fs-package", "Add Package (Oto FS)", "Ollama FS verification and automatic label")
    val laredoInventory = MobileModule(
        "laredo",
        "Envanter",
        "Laredo Warehouse",
        "/LaredoWarehouse/getwarehosue?pageSize=30&pageIndex=0",
        { q, p -> "/LaredoWarehouse/getsearch?search=${ApiClient.encode(q)}&pageSize=30&pageIndex=$p" },
        listOf("boxId", "orderId", "customerName", "cargoStatus", "carrierName")
    )
    val all = listOf(
        addPackage,
        autoFsPackage,
        laredoInventory,
        printer
    )
}
