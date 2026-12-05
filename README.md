# Лабораторна робота 5

Виконала: ІО-45 Устілова С. В.

Тема: Двосторонній бінарний та синтаксичний інтероп між мовами Java 25 LTS та Kotlin.

## 1. Варіант завдання

Варіант визначається за формулою V = N mod 3, де N — порядковий номер студента у списку групи (залікової книжки немає).

- N = 17
- V = 17 mod 3 = 2

Виконано варіант 2: оптимізатор динамічного каталогу та цінових стратегій**.

## 2. Опис проєкту

### 2.1. Мета

Двошаровий мультимовний модуль: низькорівневий Java-репозиторій цін товарів та високорівневий Kotlin-сервіс, який паралельно читає ціни на корутинах поверх віртуальних потоків Java 25 і надає Java-клієнтам зручний асинхронний фасад на `CompletableFuture`.

### 2.2. Java-модуль (пакет `ua.kpi.comsys.polyglot.java`)

- `ProductBatchQuery(List<Long> productIds, String categoryFilter)` — запит на обробку пакета товарів (record). Конструктор перевіряє аргументи на `null` і копіює список, тому запис незмінний.
- `PricingSummary(int processedCount, BigDecimal totalCatalogValue, List<String> categories)` — підсумок (record). Конструктор перевіряє, що кількість не від'ємна, а решта аргументів не `null`.
- `JavaProductRepository` — репозиторій цін. Метод `findBasePrice(long productId)` імітує блокуючий запит до бази даних (затримка 150–250 мс) і повертає `null` для невідомого товару. Метод `getStoreLocation()` повертає `"KPI-COMSYS-MAIN"`.
- `package-info.java` — розмітка Null-Safety.

### 2.3. Контракт Null-Safety (JSpecify)

Увесь Java-пакет позначено `@NullMarked`: усе в ньому вважається non-null, якщо явно не вказано інакше. Метод `findBasePrice` позначено `@Nullable` на типі значення, що повертається.

Kotlin-компілятор читає ці анотації і бачить `findBasePrice` як метод, що повертає `BigDecimal?`. Режим `-Xjspecify-annotations=strict` увімкнено явно, тому порушення контракту є помилкою компіляції: якщо прибрати обробку `null` (оператор `?: defaultPrice`), проєкт не збереться.

### 2.4. Kotlin-модуль (пакет `ua.kpi.comsys.polyglot.kotlin`)

- `ProductCatalogOptimizer` — сервіс.
  - `LoomDispatcher` — диспатчер корутин поверх віртуальних потоків: `Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()`.
  - `suspend fun calculateBatchValue(query, defaultPrice)` — через `coroutineScope` запускає по одній корутині `async(LoomDispatcher)` на кожен товар і збирає результати через `awaitAll()`. Якщо репозиторій повернув `null`, використовується ціна за замовчуванням (оператор Елвіса). Далі ціни підсумовуються у `PricingSummary`.
  - `calculateBatchValueAsync(productIds, defaultPrice = BigDecimal.TEN)` — Java-friendly фасад, що повертає `CompletableFuture<PricingSummary>`.
- `ProductExtensions.kt` — extension-функція `JavaProductRepository.storeHeader()`, яка повертає рядок `"<< STORE: ... >>"`.

### 2.5. Java-friendly ABI

- `@JvmOverloads` на `calculateBatchValueAsync`: з Java доступні обидві перегрузки, `calculateBatchValueAsync(ids)` та `calculateBatchValueAsync(ids, defaultPrice)`.
- `@Throws(IllegalArgumentException::class)`: метод кидає `IllegalArgumentException` одразу (до створення `CompletableFuture`), якщо `defaultPrice` від'ємна. Цей виняток відображається в сигнатурі для Java.
- `@JvmStatic` та `const val` у `companion object`: статична фабрика `ProductCatalogOptimizer.create(repo)` (також `create()` без аргументів) і константа `ProductCatalogOptimizer.DEFAULT_CATEGORY` викликаються з Java без `.Companion`.
- Extension-функція викликається з Java як статичний метод згенерованого класу: `ProductExtensionsKt.storeHeader(repo)`.
- `ProductCatalogOptimizer` реалізує `AutoCloseable`, тому в Java використовується `try-with-resources`.

### 2.6. Java-клієнт `HybridApp`

Клас `ua.kpi.comsys.java.HybridApp` демонструє інтероперабельність: створює репозиторій, викликає extension-функцію, створює Kotlin-сервіс і викликає асинхронний фасад з аргументами за замовчуванням та з явною ціною. Приклад виводу:

```
=== Java 25 - Kotlin Polyglot Interop Application ===
Extension Result: << STORE: KPI-COMSYS-MAIN >>
Processed result; PricingSummary[processedCount=6, totalCatalogValue=279.84, categories=[ALL]]
With defaultPrice=1.00; PricingSummary[processedCount=6, totalCatalogValue=270.84, categories=[ALL]]
Default category: ALL
```

Товар 999 невідомий репозиторію, тому для нього використовується ціна за замовчуванням (10, потім 1.00). Сума цін товарів 1–5 дорівнює 269.84.

### 2.7. Конфігурація Gradle

- Плагіни: `java`, `application`, `kotlin("jvm")` (підключений через Version Catalog).
- JDK Toolchain 25 для Java (`java { toolchain }`) та Kotlin (`kotlin { jvmToolchain(25) }`, `jvmTarget = JVM_25`).
- Залежності: JSpecify, `kotlinx-coroutines-core`, `kotlinx-coroutines-jdk8`, JUnit 5 для тестів.
- Усі версії та бібліотеки задано в `gradle/libs.versions.toml`.
- Точка входу: `mainClass = "ua.kpi.comsys.java.HybridApp"`.

### 2.8. Структура проєкту

- `src/main/java/ua/kpi/comsys/polyglot/java/` — Java-модуль;
- `src/main/kotlin/ua/kpi/comsys/polyglot/kotlin/` — Kotlin-модуль;
- `src/main/java/ua/kpi/comsys/java/HybridApp.java` — Java-клієнт;
- `src/test/java/ua/kpi/comsys/polyglot/` — юніт-тести;
- `build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `gradlew`, `gradlew.bat`.

## 3. Запуск

### 3.1. Інструменти

- JDK 25
- IntelliJ IDEA
- Gradle

### 3.2. Запуск програми

```powershell
.\gradlew run
```

Або в IntelliJ IDEA: відкрити `HybridApp.java` і натиснути зелений трикутник біля `main`.

### 3.3. Запуск тестів

В IntelliJ IDEA:

1. Відкрити проєкт через файл `build.gradle.kts` (Open as Project).
2. Вибрати JDK 25: File → Project Structure → Project → SDK.
3. Запустити тести: ПКМ на папці `src/test/java` → Run 'All Tests'.

З командного рядка (у Windows PowerShell):

```powershell
.\gradlew test
```

Повна збірка: `.\gradlew build`.

### 3.4. Які є тести

- `ModelRecordsTest` — валідація та незмінність records;
- `JavaProductRepositoryTest` — відомий і невідомий товар, затримка, обробка переривання;
- `ProductCatalogOptimizerTest` — перевірка Kotlin-сервісу з боку Java: підсумовування, ціна за замовчуванням, перегрузки `@JvmOverloads`, валідація, паралельність, виконання на віртуальних потоках, 5 000 одночасних блокуючих читань, помилка репозиторію, виклик фабрики та extension-функції без `.Companion`.

### 3.5. Верифікація версії байткоду

Після `.\gradlew build` перевірити версію байткоду утилітою `javap` (у PowerShell):

```powershell
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/ProductCatalogOptimizer.class | Select-String "major version"
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/ProductExtensionsKt.class | Select-String "major version"
javap -v build/classes/java/main/ua/kpi/comsys/java/HybridApp.class | Select-String "major version"
```

