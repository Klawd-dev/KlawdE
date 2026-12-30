package com.example.data.remote

import com.example.core.time.DateUtil
import com.example.data.local.AttendanceEventUi
import com.example.data.local.EventKind
import com.example.data.local.GradeEntity
import com.example.data.local.HomeworkEntity
import com.example.data.local.LessonEntity
import com.example.data.local.MealItemUi
import com.example.data.local.MoskvenokTxUi
import com.example.data.local.ProfileEntity
import com.example.data.local.SchoolEventUi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlin.math.roundToInt

/**
 * Defensive kotlinx.serialization JsonElement parser for real school.mos.ru responses.
 * Handles both familyweb and familymp schema variations without crashing on optional/renamed keys.
 */
object MeshJsonParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseProfiles(rawBody: String): List<ProfileEntity> {
        val root = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull() ?: return emptyList()
        val profileObj = root.obj("profile")
        val role = profileObj?.str("type")?.uppercase() ?: "STUDENT"

        val children = root.arr("children")
        if (!children.isNullOrEmpty()) {
            return children.mapIndexedNotNull { idx, elem ->
                val child = elem as? JsonObject ?: return@mapIndexedNotNull null
                val id = child.str("id")
                    ?: child.str("student_id")
                    ?: child.str("contingent_guid")
                    ?: return@mapIndexedNotNull null
                val firstName = child.str("first_name").orEmpty()
                val lastName = child.str("last_name").orEmpty()
                val middleName = child.str("middle_name").orEmpty()
                val fullName = listOf(lastName, firstName, middleName)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { child.str("name") ?: "Ученик МЭШ" }
                val shortName = firstName.ifBlank { fullName.substringBefore(" ") }
                val className = child.str("class_name")
                    ?: child.obj("class_unit")?.str("name")
                    ?: child.str("class_level_id")?.let { "$it класс" }
                    ?: "Класс не указан"
                val schoolName = child.obj("school")?.str("short_name")
                    ?: child.obj("school")?.str("name")
                    ?: child.str("school_name")
                    ?: "school.mos.ru"

                val rawBalance = child.moneyToRubles("balance")
                    ?: child.moneyToRubles("balance_kopeck")
                    ?: child.moneyToRubles("balance_kopecks")
                    ?: 0

                ProfileEntity(
                    id = id,
                    fullName = fullName,
                    shortName = shortName,
                    className = className,
                    schoolName = schoolName,
                    role = if (role.contains("PARENT")) "PARENT" else "STUDENT",
                    isActive = idx == 0,
                    moskvenokBalanceRub = rawBalance,
                    averageGrade = child.double("average_mark")?.toFloat() ?: 0f,
                )
            }
        }

        // Single student profile fallback
        val target = profileObj ?: root
        val id = target.str("id")
            ?: target.str("student_id")
            ?: target.str("person_id")
            ?: return emptyList()
        val firstName = target.str("first_name").orEmpty()
        val lastName = target.str("last_name").orEmpty()
        val middleName = target.str("middle_name").orEmpty()
        val fullName = listOf(lastName, firstName, middleName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Аккаунт МЭШ" }
        val shortName = firstName.ifBlank { fullName.substringBefore(" ") }

        return listOf(
            ProfileEntity(
                id = id,
                fullName = fullName,
                shortName = shortName,
                className = target.str("class_name") ?: "Учебный профиль",
                schoolName = target.obj("school")?.str("short_name") ?: "school.mos.ru",
                role = if (role.contains("PARENT")) "PARENT" else "STUDENT",
                isActive = true,
                moskvenokBalanceRub = target.moneyToRubles("balance") ?: 0,
                averageGrade = target.double("average_mark")?.toFloat() ?: 0f,
            ),
        )
    }

    /** Extracts the parent/profile ID used in Profile-Id header if present in /profile JSON. */
    fun extractAccountProfileId(rawBody: String): String? {
        val root = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull() ?: return null
        return root.obj("profile")?.str("id") ?: root.str("id")
    }

    data class ParsedDaySchedule(
        val lessons: List<LessonEntity>,
        val inlineHomeworks: List<HomeworkEntity>,
        val inlineGrades: List<GradeEntity>,
    )

    fun parseScheduleDay(
        rawBody: String,
        profileId: String,
        requestedDateIso: String,
    ): ParsedDaySchedule {
        val rootElem = runCatching { json.parseToJsonElement(rawBody) }.getOrNull()
            ?: return ParsedDaySchedule(emptyList(), emptyList(), emptyList())

        val rootDate = (rootElem as? JsonObject)?.str("date")?.take(10)

        // Support { "days": [ { "date": "...", "lessons": [...] } ] } structure as well as { "activities": [...] }
        val activities: List<Pair<String?, JsonObject>> = when (rootElem) {
            is JsonObject -> {
                val daysArr = rootElem.arr("days")
                if (!daysArr.isNullOrEmpty()) {
                    daysArr.flatMap { dayElem ->
                        val dayObj = dayElem as? JsonObject ?: return@flatMap emptyList()
                        val dDate = dayObj.str("date")?.take(10)
                        val dayItems = dayObj.arr("activities") ?: dayObj.arr("lessons") ?: JsonArray(emptyList())
                        dayItems.mapNotNull { item ->
                            (item as? JsonObject)?.let { dDate to it }
                        }
                    }
                } else {
                    val flat = rootElem.arr("activities")
                        ?: rootElem.arr("payload")
                        ?: rootElem.arr("items")
                        ?: rootElem.arr("lessons")
                        ?: JsonArray(emptyList())
                    flat.mapNotNull { item -> (item as? JsonObject)?.let { rootDate to it } }
                }
            }
            is JsonArray -> rootElem.mapNotNull { item -> (item as? JsonObject)?.let { null to it } }
            else -> emptyList()
        }

        val lessons = ArrayList<LessonEntity>()
        val homeworks = ArrayList<HomeworkEntity>()
        val grades = ArrayList<GradeEntity>()

        activities.forEachIndexed { idx, (containerDate, act) ->
            val type = act.str("type")?.uppercase()
            if (type != null && type != "LESSON" && !act.containsKey("lesson")) {
                return@forEachIndexed
            }
            val lessonObj = act.obj("lesson") ?: act

            // Determine the item's true date so lessons from another day NEVER leak onto requestedDateIso.
            val itemDate = extractIsoDate(
                act.str("date"),
                lessonObj.str("date"),
                lessonObj.str("lesson_date"),
                act.str("begin_utc"),
                lessonObj.str("begin_utc"),
                act.str("begin_time")?.takeIf { it.contains("T") || it.length >= 10 },
                lessonObj.str("begin_time")?.takeIf { it.contains("T") || it.length >= 10 },
                act.str("start_at"),
                lessonObj.str("start_at"),
                containerDate,
            )
            if (itemDate != null && itemDate != requestedDateIso) {
                return@forEachIndexed
            }
            val actualDate = itemDate ?: requestedDateIso

            val rawId = lessonObj.str("schedule_item_id")
                ?: lessonObj.str("id")
                ?: act.str("id")
                ?: "${idx + 1}"

            // Scope Room primary key strictly by date + profile so recurring/template IDs never overwrite other days!
            val scopedLessonId = "${actualDate}_${rawId}"

            val subject = lessonObj.str("subject_name")
                ?: lessonObj.obj("subject")?.str("name")
                ?: act.str("subject_name")
                ?: act.str("info")?.takeIf { it.isNotBlank() }
                ?: return@forEachIndexed

            val beginTime = act.str("begin_time")
                ?: lessonObj.str("begin_time")
                ?: act.str("start_time")
                ?: lessonObj.str("start_time")
                ?: ""
            val endTime = act.str("end_time")
                ?: lessonObj.str("end_time")
                ?: act.str("finish_time")
                ?: lessonObj.str("finish_time")
                ?: ""
            val startMinutes = parseTimeToMinutes(beginTime) ?: (8 * 60 + 30 + idx * 55)
            val endMinutes = parseTimeToMinutes(endTime) ?: (startMinutes + 45)

            val teacherObj = lessonObj.obj("teacher") ?: act.obj("teacher")
            val teacher = if (teacherObj != null) {
                listOf(
                    teacherObj.str("last_name").orEmpty(),
                    teacherObj.str("first_name").orEmpty(),
                    teacherObj.str("middle_name").orEmpty(),
                ).filter { it.isNotBlank() }.joinToString(" ")
            } else {
                lessonObj.str("teacher_name") ?: act.str("teacher_name").orEmpty()
            }

            val room = act.str("room_number")
                ?: lessonObj.str("room_number")
                ?: act.str("room")
                ?: lessonObj.str("room")
                ?: "—"
            val building = act.str("building_name")
                ?: lessonObj.str("building_name")
                ?: ""

            val isCancelled = act.bool("is_cancelled") == true || lessonObj.bool("is_cancelled") == true
            val isReplaced = act.bool("replaced") == true || lessonObj.bool("replaced") == true
            val status = when {
                isCancelled -> "CANCELLED"
                isReplaced -> "SUBSTITUTED"
                else -> "NORMAL"
            }

            val order = act.int("order_number")
                ?: lessonObj.int("number")
                ?: act.int("number")
                ?: (idx + 1)

            val topic = lessonObj.str("topic")
                ?: act.str("lesson_theme")
                ?: lessonObj.str("theme")
                ?: act.str("info")
                ?: ""

            val lessonEntity = LessonEntity(
                id = scopedLessonId,
                profileId = profileId,
                dateIso = actualDate,
                orderNumber = order,
                subject = subject,
                shortSubject = subject.substringBefore(" (").take(26),
                teacher = teacher,
                room = room,
                building = building,
                topic = topic,
                startMinutes = startMinutes,
                endMinutes = endMinutes,
                status = status,
                statusNote = if (isReplaced) "Замена урока" else if (isCancelled) "Урок отменён" else null,
                isControlWork = lessonObj.str("lesson_education_type")?.contains("контроль", true) == true,
                hasMeshLibraryMaterial = (lessonObj.arr("materials")?.isNotEmpty() == true),
                contentHash = 0,
            )
            lessons += lessonEntity.copy(contentHash = lessonEntity.hashCode())

            // Inline homework if present in schedule payload
            val hwText = lessonObj.str("homework")
                ?: act.str("homework")
                ?: lessonObj.obj("homework_entry")?.str("description")
                ?: lessonObj.obj("homework")?.str("text")
            if (!hwText.isNullOrBlank()) {
                val hwId = "hw_$scopedLessonId"
                val hwEntity = HomeworkEntity(
                    id = hwId,
                    profileId = profileId,
                    lessonId = scopedLessonId,
                    lessonDateIso = actualDate,
                    subject = lessonEntity.shortSubject,
                    description = hwText.trim(),
                    isCompletedLocal = lessonObj.bool("is_done") == true,
                    personalNote = "",
                    attachmentsCount = lessonObj.arr("homework_materials")?.size ?: 0,
                    hasMeshLink = lessonObj.arr("materials")?.isNotEmpty() == true,
                    isTestPrep = hwText.contains("контрольн", true) || hwText.contains("тест", true),
                    contentHash = 0,
                )
                homeworks += hwEntity.copy(contentHash = hwEntity.hashCode())
            }

            // Inline marks if present in schedule payload
            val marksArr = lessonObj.arr("marks") ?: act.arr("marks")
            marksArr?.forEachIndexed { mIdx, markElem ->
                val m = markElem as? JsonObject ?: return@forEachIndexed
                val rawVal = m.str("value") ?: m.int("value")?.toString() ?: return@forEachIndexed
                val numVal = rawVal.toIntOrNull() ?: return@forEachIndexed
                val mId = m.str("id") ?: "mk_${scopedLessonId}_$mIdx"
                val gEntity = GradeEntity(
                    id = mId,
                    profileId = profileId,
                    lessonId = scopedLessonId,
                    dateIso = actualDate,
                    subject = lessonEntity.shortSubject,
                    value = numVal.coerceIn(1, 5),
                    weight = (m.int("weight") ?: 1).coerceIn(1, 5),
                    workType = m.str("control_form_name") ?: m.str("mark_type") ?: "Оценка",
                    teacherComment = m.str("comment")?.takeIf { it.isNotBlank() },
                    periodId = inferPeriodId(actualDate),
                    contentHash = 0,
                )
                grades += gEntity.copy(contentHash = gEntity.hashCode())
            }
        }

        // Deduplicate by scoped ID and keep chronological order
        return ParsedDaySchedule(
            lessons = lessons.distinctBy { it.id }.sortedWith(compareBy({ it.orderNumber }, { it.startMinutes })),
            inlineHomeworks = homeworks.distinctBy { it.id },
            inlineGrades = grades.distinctBy { it.id },
        )
    }

    /**
     * Parses a multi-day schedule response (when dates=from,to is supported or days[] is returned).
     */
    fun parseScheduleRange(
        rawBody: String,
        profileId: String,
    ): Map<String, ParsedDaySchedule> {
        val rootElem = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() ?: return emptyMap()
        val datesFound = LinkedHashSet<String>()
        if (rootElem is JsonObject) {
            rootElem.str("date")?.take(10)?.takeIf(::isIsoDate)?.let(datesFound::add)
            rootElem.arr("days")?.forEach { d ->
                (d as? JsonObject)?.str("date")?.take(10)?.takeIf(::isIsoDate)?.let(datesFound::add)
            }
            val list = rootElem.arr("activities") ?: rootElem.arr("payload") ?: rootElem.arr("items")
            list?.forEach { item ->
                val obj = item as? JsonObject ?: return@forEach
                val lessonObj = obj.obj("lesson") ?: obj
                extractIsoDate(
                    obj.str("date"),
                    lessonObj.str("date"),
                    lessonObj.str("lesson_date"),
                    obj.str("begin_utc"),
                    lessonObj.str("begin_utc"),
                    obj.str("start_at"),
                )?.let(datesFound::add)
            }
        }
        return datesFound.associateWith { dateIso ->
            parseScheduleDay(rawBody, profileId, dateIso)
        }
    }

    fun parseHomeworks(rawBody: String, profileId: String): List<HomeworkEntity> {
        val rootElem = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() ?: return emptyList()
        val items = when (rootElem) {
            is JsonObject -> rootElem.arr("payload") ?: rootElem.arr("items") ?: rootElem.arr("homeworks") ?: JsonArray(emptyList())
            is JsonArray -> rootElem
            else -> JsonArray(emptyList())
        }
        return items.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val desc = obj.str("description")
                ?: obj.str("homework")
                ?: obj.str("text")
                ?: return@mapNotNull null
            val dateIso = extractIsoDate(
                obj.str("date"),
                obj.str("date_prepared_for"),
                obj.str("lesson_date"),
            ) ?: return@mapNotNull null
            val subject = obj.str("subject_name")
                ?: obj.obj("subject")?.str("name")
                ?: "Предмет"
            val rawLessonId = obj.str("lesson_id") ?: obj.str("schedule_item_id")
            val id = obj.str("homework_entry_student_id")
                ?: obj.str("id")
                ?: "hw_${profileId}_${dateIso}_${subject.hashCode()}"
            val attachments = obj.arr("additional_materials")?.size
                ?: obj.arr("materials")?.size
                ?: 0
            val scopedLessonId = if (!rawLessonId.isNullOrBlank()) "${dateIso}_$rawLessonId" else "ls_$id"
            val entity = HomeworkEntity(
                id = id,
                profileId = profileId,
                lessonId = scopedLessonId,
                lessonDateIso = dateIso,
                subject = subject.substringBefore(" (").take(26),
                description = desc.trim(),
                isCompletedLocal = obj.bool("is_done") == true,
                personalNote = "",
                attachmentsCount = attachments,
                hasMeshLink = attachments > 0,
                isTestPrep = desc.contains("контрольн", true) || obj.bool("is_control") == true,
                contentHash = 0,
            )
            entity.copy(contentHash = entity.hashCode())
        }
    }

    fun parseGrades(rawBody: String, profileId: String): List<GradeEntity> {
        val rootElem = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() ?: return emptyList()
        val items = when (rootElem) {
            is JsonObject -> rootElem.arr("payload") ?: rootElem.arr("items") ?: rootElem.arr("marks") ?: JsonArray(emptyList())
            is JsonArray -> rootElem
            else -> JsonArray(emptyList())
        }
        return items.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val valStr = obj.str("value") ?: obj.int("value")?.toString() ?: return@mapNotNull null
            val numeric = valStr.toIntOrNull() ?: return@mapNotNull null
            val dateIso = extractIsoDate(obj.str("date"), obj.str("created_at")) ?: return@mapNotNull null
            val subject = obj.str("subject_name")
                ?: obj.obj("subject")?.str("name")
                ?: "Предмет"
            val id = obj.str("id") ?: "gr_${profileId}_${dateIso}_${subject.hashCode()}_$numeric"
            val rawLessonId = obj.str("lesson_id") ?: obj.str("schedule_item_id")
            val scopedLessonId = if (!rawLessonId.isNullOrBlank()) "${dateIso}_$rawLessonId" else "ls_$id"
            val entity = GradeEntity(
                id = id,
                profileId = profileId,
                lessonId = scopedLessonId,
                dateIso = dateIso,
                subject = subject.substringBefore(" (").take(26),
                value = numeric.coerceIn(1, 5),
                weight = (obj.int("weight") ?: 1).coerceIn(1, 5),
                workType = obj.str("control_form_name") ?: obj.str("comment")?.take(30) ?: "Оценка",
                teacherComment = obj.str("comment")?.takeIf { it.isNotBlank() },
                periodId = inferPeriodId(dateIso),
                contentHash = 0,
            )
            entity.copy(contentHash = entity.hashCode())
        }
    }

    /**
     * Parses school.mos.ru /visits response (supports both flat visit records and nested days -> visits).
     */
    fun parseVisits(rawBody: String): List<AttendanceEventUi> {
        val rootElem = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() ?: return emptyList()
        val payloadArr = when (rootElem) {
            is JsonObject -> rootElem.arr("payload") ?: rootElem.arr("visits") ?: rootElem.arr("items") ?: JsonArray(emptyList())
            is JsonArray -> rootElem
            else -> JsonArray(emptyList())
        }
        val today = DateUtil.todayIso()
        val results = ArrayList<AttendanceEventUi>()

        payloadArr.forEachIndexed { idx, elem ->
            val obj = elem as? JsonObject ?: return@forEachIndexed
            val dateIso = extractIsoDate(obj.str("date"), obj.str("day"), obj.str("in")) ?: today
            val nestedVisits = obj.arr("visits")
            if (!nestedVisits.isNullOrEmpty()) {
                nestedVisits.forEachIndexed { vIdx, vElem ->
                    val v = vElem as? JsonObject ?: return@forEachIndexed
                    val tIn = formatShortTime(v.str("in") ?: v.str("enter_time") ?: v.str("time_in"))
                    val tOutRaw = v.str("out") ?: v.str("exit_time") ?: v.str("time_out")
                    val tOut = tOutRaw?.let(::formatShortTime)?.takeIf { it != "—" }
                    val checkpoint = v.str("address")
                        ?: v.str("school_name")
                        ?: v.str("short_name")
                        ?: obj.str("address")
                        ?: "Вход в школу"
                    results += AttendanceEventUi(
                        id = v.str("id") ?: "visit_${dateIso}_${idx}_$vIdx",
                        dateLabel = formatDateLabel(dateIso),
                        timeIn = tIn,
                        timeOut = tOut,
                        checkpoint = checkpoint,
                        isInsideNow = (dateIso == today && tOut == null && tIn != "—"),
                    )
                }
            } else {
                val tIn = formatShortTime(obj.str("in") ?: obj.str("enter_time") ?: obj.str("time_in") ?: obj.str("time"))
                val tOutRaw = obj.str("out") ?: obj.str("exit_time") ?: obj.str("time_out")
                val tOut = tOutRaw?.let(::formatShortTime)?.takeIf { it != "—" }
                val checkpoint = obj.str("address")
                    ?: obj.str("school_name")
                    ?: obj.str("checkpoint")
                    ?: "Вход в школу"
                if (tIn != "—" || tOut != null) {
                    results += AttendanceEventUi(
                        id = obj.str("id") ?: "visit_${dateIso}_$idx",
                        dateLabel = formatDateLabel(dateIso),
                        timeIn = tIn,
                        timeOut = tOut,
                        checkpoint = checkpoint,
                        isInsideNow = (dateIso == today && tOut == null && tIn != "—"),
                    )
                }
            }
        }
        return results
    }

    data class ParsedBilling(
        val balanceRub: Int?,
        val transactions: List<MoskvenokTxUi>,
    )

    /**
     * Parses Moskvenok balance & transaction history from days_balance_info / billing/balance / billing/operations.
     * MESH typically returns integer values in kopecks for billing endpoints.
     */
    fun parseBilling(rawBody: String, assumeKopecks: Boolean = true): ParsedBilling {
        val rootElem = runCatching { json.parseToJsonElement(rawBody) }.getOrNull()
            ?: return ParsedBilling(null, emptyList())

        var balanceRub: Int? = null
        val txs = ArrayList<MoskvenokTxUi>()

        if (rootElem is JsonObject) {
            balanceRub = rootElem.extractBalanceRub(assumeKopecks)
                ?: rootElem.obj("payload")?.extractBalanceRub(assumeKopecks)
                ?: rootElem.obj("data")?.extractBalanceRub(assumeKopecks)
                ?: rootElem.obj("account")?.extractBalanceRub(assumeKopecks)

            // Check direct transaction arrays
            val directTxs = rootElem.arr("transactions")
                ?: rootElem.arr("operations")
                ?: rootElem.arr("payload")
                ?: rootElem.arr("items")
            directTxs?.forEachIndexed { idx, elem ->
                val obj = elem as? JsonObject ?: return@forEachIndexed
                // days_balance_info nests transactions inside day objects
                val nested = obj.arr("transactions") ?: obj.arr("operations")
                val dayDate = extractIsoDate(obj.str("date"), obj.str("day"))
                if (!nested.isNullOrEmpty()) {
                    if (balanceRub == null) {
                        balanceRub = obj.extractBalanceRub(assumeKopecks)
                    }
                    nested.forEachIndexed { tIdx, tElem ->
                        val tObj = tElem as? JsonObject ?: return@forEachIndexed
                        parseSingleTx(tObj, dayDate, "tx_${idx}_$tIdx", assumeKopecks)?.let(txs::add)
                    }
                } else if (obj.containsKey("sum") || obj.containsKey("amount") || obj.containsKey("sum_kopeck") || obj.containsKey("title")) {
                    parseSingleTx(obj, dayDate, "tx_$idx", assumeKopecks)?.let(txs::add)
                }
            }

            // Also parse "days" array used by days_balance_info
            rootElem.arr("days")?.forEachIndexed { dIdx, dElem ->
                val dObj = dElem as? JsonObject ?: return@forEachIndexed
                val dayDate = extractIsoDate(dObj.str("date"))
                if (balanceRub == null) {
                    balanceRub = dObj.extractBalanceRub(assumeKopecks)
                }
                dObj.arr("transactions")?.forEachIndexed { tIdx, tElem ->
                    val tObj = tElem as? JsonObject ?: return@forEachIndexed
                    parseSingleTx(tObj, dayDate, "daytx_${dIdx}_$tIdx", assumeKopecks)?.let(txs::add)
                }
                dObj.arr("items")?.forEachIndexed { tIdx, tElem ->
                    val tObj = tElem as? JsonObject ?: return@forEachIndexed
                    parseSingleTx(tObj, dayDate, "dayitem_${dIdx}_$tIdx", assumeKopecks)?.let(txs::add)
                }
            }
        } else if (rootElem is JsonArray) {
            rootElem.forEachIndexed { idx, elem ->
                val obj = elem as? JsonObject ?: return@forEachIndexed
                if (balanceRub == null) balanceRub = obj.extractBalanceRub(assumeKopecks)
                val nested = obj.arr("transactions") ?: obj.arr("operations")
                val dayDate = extractIsoDate(obj.str("date"))
                if (!nested.isNullOrEmpty()) {
                    nested.forEachIndexed { tIdx, tElem ->
                        val tObj = tElem as? JsonObject ?: return@forEachIndexed
                        parseSingleTx(tObj, dayDate, "arrtx_${idx}_$tIdx", assumeKopecks)?.let(txs::add)
                    }
                } else {
                    parseSingleTx(obj, dayDate, "arr_$idx", assumeKopecks)?.let(txs::add)
                }
            }
        }

        return ParsedBilling(
            balanceRub = balanceRub,
            transactions = txs.distinctBy { it.id },
        )
    }

    private fun parseSingleTx(
        obj: JsonObject,
        fallbackDateIso: String?,
        fallbackId: String,
        assumeKopecks: Boolean,
    ): MoskvenokTxUi? {
        val rawTitle = obj.str("title")
            ?: obj.str("name")
            ?: obj.str("description")
            ?: obj.str("purpose")
            ?: obj.str("type_name")
            ?: obj.obj("item")?.str("name")
            ?: return null

        val amountRub = obj.moneyToRubles("sum", assumeKopecks)
            ?: obj.moneyToRubles("amount", assumeKopecks)
            ?: obj.moneyToRubles("sum_kopeck", forceKopecks = true)
            ?: obj.moneyToRubles("price", assumeKopecks)
            ?: 0

        val typeStr = (obj.str("type") ?: obj.str("operation_type") ?: "").uppercase()
        val signedAmount = when {
            typeStr.contains("DEPOSIT") || typeStr.contains("INCOME") || typeStr.contains("TOPUP") || rawTitle.contains("пополнен", true) ->
                kotlin.math.abs(amountRub)
            typeStr.contains("EXPENSE") || typeStr.contains("WITHDRAW") || typeStr.contains("PURCHASE") || typeStr.contains("WRITE_OFF") ->
                -kotlin.math.abs(amountRub)
            else -> amountRub
        }

        val rawDate = obj.str("date") ?: obj.str("created_at") ?: obj.str("datetime") ?: fallbackDateIso
        val dateIso = extractIsoDate(rawDate)
        val dateLabel = dateIso?.let(::formatDateLabel) ?: "Операция"
        val timeLabel = formatShortTime(obj.str("time") ?: rawDate)

        return MoskvenokTxUi(
            id = obj.str("id") ?: fallbackId,
            title = rawTitle.trim(),
            dateLabel = dateLabel,
            timeLabel = timeLabel,
            amountRub = signedAmount,
        )
    }

    /**
     * Parses school canteen meals/menu from /meals or /menu responses.
     */
    fun parseMeals(rawBody: String): List<MealItemUi> {
        val rootElem = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() ?: return emptyList()
        val results = ArrayList<MealItemUi>()

        fun extractFromArray(arr: JsonArray, defaultCategory: String) {
            arr.forEachIndexed { idx, elem ->
                val obj = elem as? JsonObject ?: return@forEachIndexed
                val category = obj.str("category")
                    ?: obj.str("meal_type")
                    ?: obj.str("name")?.takeIf { obj.arr("items") != null || obj.arr("dishes") != null || obj.arr("meals") != null }
                    ?: defaultCategory

                val nestedDishes = obj.arr("items") ?: obj.arr("dishes") ?: obj.arr("meals")
                if (!nestedDishes.isNullOrEmpty()) {
                    extractFromArray(nestedDishes, category)
                    return@forEachIndexed
                }

                val title = obj.str("title")
                    ?: obj.str("name")
                    ?: obj.str("dish_name")
                    ?: obj.str("description")
                    ?: return@forEachIndexed
                val price = obj.moneyToRubles("price", assumeKopecks = false)
                    ?: obj.moneyToRubles("price_kopeck", forceKopecks = true)
                    ?: obj.moneyToRubles("cost", assumeKopecks = false)
                    ?: 0
                val kcal = obj.int("calories")
                    ?: obj.int("kcal")
                    ?: obj.int("energy_value")
                    ?: obj.double("calories")?.roundToInt()
                    ?: 0

                results += MealItemUi(
                    id = obj.str("id") ?: "meal_${defaultCategory}_$idx",
                    category = category,
                    title = title.trim(),
                    caloriesKcal = kcal,
                    priceRub = price,
                )
            }
        }

        when (rootElem) {
            is JsonObject -> {
                val mainArr = rootElem.arr("payload")
                    ?: rootElem.arr("items")
                    ?: rootElem.arr("meals")
                    ?: rootElem.arr("menu")
                    ?: rootElem.arr("categories")
                if (!mainArr.isNullOrEmpty()) {
                    extractFromArray(mainArr, "Меню")
                }
                rootElem.arr("days")?.forEach { dElem ->
                    val dObj = dElem as? JsonObject ?: return@forEach
                    val arr = dObj.arr("meals") ?: dObj.arr("items") ?: dObj.arr("categories")
                    if (!arr.isNullOrEmpty()) extractFromArray(arr, "Меню дня")
                }
            }
            is JsonArray -> extractFromArray(rootElem, "Меню")
            else -> Unit
        }
        return results.distinctBy { it.id }
    }

    /**
     * Parses notifications/events from /notifications/search, /notifications, or /eventcalendar/v1/api/events.
     */
    fun parseNotifications(rawBody: String): List<SchoolEventUi> {
        val rootElem = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() ?: return emptyList()
        val arr = when (rootElem) {
            is JsonObject -> rootElem.arr("payload")
                ?: rootElem.arr("notifications")
                ?: rootElem.arr("response")
                ?: rootElem.arr("items")
                ?: rootElem.arr("events")
                ?: JsonArray(emptyList())
            is JsonArray -> rootElem
            else -> JsonArray(emptyList())
        }

        return arr.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val rawType = (obj.str("event_type") ?: obj.str("type") ?: obj.str("source") ?: "").lowercase()
            val title = obj.str("title")
                ?: obj.str("header")
                ?: obj.str("subject_name")
                ?: obj.str("event_name")
                ?: obj.str("message")?.take(48)
                ?: return@mapIndexedNotNull null
            val subtitle = obj.str("text")
                ?: obj.str("description")
                ?: obj.str("body")
                ?: obj.str("comment")
                ?: obj.str("subject_name")
                ?: ""

            val kind = when {
                rawType.contains("mark") || rawType.contains("grade") || title.contains("оценк", true) -> EventKind.GRADE
                rawType.contains("homework") || title.contains("домашн", true) || title.contains("дз", true) -> EventKind.HOMEWORK
                rawType.contains("visit") || rawType.contains("enter") || rawType.contains("exit") || title.contains("вход", true) || title.contains("выход", true) -> EventKind.ATTENDANCE
                else -> EventKind.SCHEDULE
            }

            val dateStr = obj.str("created_at") ?: obj.str("date") ?: obj.str("start_at") ?: obj.str("datetime")
            val timeLabel = dateStr?.let { raw ->
                val iso = extractIsoDate(raw)
                val time = formatShortTime(raw)
                when {
                    iso != null && time != "—" -> "${formatDateLabel(iso)}, $time"
                    iso != null -> formatDateLabel(iso)
                    else -> time
                }
            } ?: ""

            val isRead = obj.bool("is_read") ?: obj.bool("read") ?: true

            SchoolEventUi(
                id = obj.str("id") ?: "ev_$idx",
                kind = kind,
                title = title.trim(),
                subtitle = subtitle.trim().ifBlank { "Событие МЭШ" },
                timeAgo = timeLabel,
                isUnread = !isRead,
            )
        }
    }

    private fun JsonObject.extractBalanceRub(assumeKopecks: Boolean): Int? {
        return moneyToRubles("balance_kopecks", forceKopecks = true)
            ?: moneyToRubles("balance_kopeck", forceKopecks = true)
            ?: moneyToRubles("balance", assumeKopecks = assumeKopecks)
            ?: moneyToRubles("amount", assumeKopecks = assumeKopecks)
            ?: moneyToRubles("total_balance", assumeKopecks = assumeKopecks)
    }

    private fun JsonObject.moneyToRubles(
        key: String,
        assumeKopecks: Boolean = false,
        forceKopecks: Boolean = false,
    ): Int? {
        val prim = this[key] as? JsonPrimitive ?: return null
        val content = prim.contentOrNull?.takeIf { it != "null" && it.isNotBlank() } ?: return null
        val isFloatString = content.contains(".") || content.contains(",")
        val numeric = content.replace(",", ".").toDoubleOrNull() ?: return null
        return when {
            forceKopecks -> (numeric / 100.0).roundToInt()
            isFloatString -> numeric.roundToInt()
            assumeKopecks -> (numeric / 100.0).roundToInt()
            else -> numeric.roundToInt()
        }
    }

    private fun extractIsoDate(vararg candidates: String?): String? {
        for (raw in candidates) {
            if (raw.isNullOrBlank()) continue
            val prefix = raw.take(10)
            if (isIsoDate(prefix)) return prefix
        }
        return null
    }

    private fun isIsoDate(s: String): Boolean {
        return s.length == 10 && s[4] == '-' && s[7] == '-' &&
            s.substring(0, 4).all(Char::isDigit) &&
            s.substring(5, 7).all(Char::isDigit) &&
            s.substring(8, 10).all(Char::isDigit)
    }

    private fun formatDateLabel(dateIso: String): String {
        val today = DateUtil.todayIso()
        return when (dateIso) {
            today -> "Сегодня"
            DateUtil.addDays(today, -1) -> "Вчера"
            DateUtil.addDays(today, 1) -> "Завтра"
            else -> DateUtil.shortDateHeader(dateIso)
        }
    }

    private fun formatShortTime(raw: String?): String {
        if (raw.isNullOrBlank()) return "—"
        val minutes = parseTimeToMinutes(raw) ?: return "—"
        return DateUtil.formatMinutes(minutes)
    }

    private fun inferPeriodId(dateIso: String): String {
        val month = dateIso.split("-").getOrNull(1)?.toIntOrNull() ?: 12
        return when (month) {
            9, 10 -> "T1"
            11 -> if ((dateIso.split("-").getOrNull(2)?.toIntOrNull() ?: 1) <= 20) "T1" else "T2"
            12, 1, 2 -> "T2"
            else -> "T3"
        }
    }

    private fun parseTimeToMinutes(raw: String): Int? {
        // Supports "08:30", "08:30:00", "2026-12-30T08:30:00", "2026-12-30 08:30:00"
        val timePart = when {
            raw.contains("T") -> raw.substringAfter("T")
            raw.contains(" ") -> raw.substringAfter(" ")
            else -> raw
        }
        val parts = timePart.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it != "null" }

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.double(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.obj(key: String): JsonObject? =
        this[key] as? JsonObject

    private fun JsonObject.arr(key: String): JsonArray? =
        this[key]?.let { runCatching { it.jsonArray }.getOrNull() }
}
