package ua.kpi.comsys.polyglot.kotlin

import ua.kpi.comsys.polyglot.java.JavaProductRepository

/**
 * Extension-функція для Java-класу репозиторію.
 * З Java викликається як статичний метод: `ProductExtensionsKt.storeHeader(repo)`.
 */
fun JavaProductRepository.storeHeader(): String = "<< STORE: ${getStoreLocation()} >>"
