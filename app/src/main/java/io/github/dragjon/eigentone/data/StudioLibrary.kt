package io.github.dragjon.eigentone.data

import kotlinx.serialization.Serializable

/** A room the user designed and named, kept for the library. Text, so a later design setting can't stop it loading. */
@Serializable
data class StudioRoom(val id: String, val name: String, val design: String)

/**
 * Everything Studio can play through, for the library: recorded speakers, rooms made from settings, the user's own
 * rooms and the files they've loaded. Names and descriptions are string resources, looked up by the screen.
 */
object StudioLibrary {
    enum class Category { SPEAKERS, REAL, CHURCHES, SMALL, MEDIUM, LARGE, YOUR_ROOMS, YOUR_FILES }

    /** Who recorded a real place, for its credit. */
    enum class Source { MIT, AACHEN, CREMONA }

    /** A recorded place, in the app's assets as studio/real_<key>.wav. Names are ui_real_<key> strings. */
    class Real(val key: String, val category: Category, val source: Source) {
        val id: String get() = Studio.BUILT_IN + "real_" + key
    }

    val real: List<Real> = listOf(
        Real("small_bathroom", Category.REAL, Source.MIT),
        Real("big_living_room", Category.REAL, Source.MIT),
        Real("log_cabin", Category.REAL, Source.MIT),
        Real("basement", Category.REAL, Source.MIT),
        Real("home_garage", Category.REAL, Source.MIT),
        Real("car", Category.REAL, Source.MIT),
        Real("coffee_shop", Category.REAL, Source.MIT),
        Real("wine_bar", Category.REAL, Source.MIT),
        Real("sports_bar", Category.REAL, Source.MIT),
        Real("billiards_room", Category.REAL, Source.MIT),
        Real("bookstore", Category.REAL, Source.MIT),
        Real("public_library", Category.REAL, Source.MIT),
        Real("art_gallery", Category.REAL, Source.MIT),
        Real("drama_studio", Category.REAL, Source.MIT),
        Real("auditorium", Category.REAL, Source.MIT),
        Real("cinema", Category.REAL, Source.MIT),
        Real("hotel_ballroom", Category.REAL, Source.MIT),
        Real("atrium", Category.REAL, Source.MIT),
        Real("long_corridor", Category.REAL, Source.MIT),
        Real("school_stairwell", Category.REAL, Source.MIT),
        Real("stairwell", Category.REAL, Source.MIT),
        Real("school_gym", Category.REAL, Source.MIT),
        Real("swimming_pool", Category.REAL, Source.MIT),
        Real("supermarket", Category.REAL, Source.MIT),
        Real("food_court", Category.REAL, Source.MIT),
        Real("train_station", Category.REAL, Source.MIT),
        Real("subway_station", Category.REAL, Source.MIT),
        Real("small_subway_station", Category.REAL, Source.MIT),
        Real("subway_train", Category.REAL, Source.MIT),
        Real("tram_shelter", Category.REAL, Source.MIT),
        Real("forest", Category.REAL, Source.MIT),
        Real("church_front", Category.CHURCHES, Source.CREMONA),
        Real("church_middle", Category.CHURCHES, Source.CREMONA),
        Real("church_back", Category.CHURCHES, Source.CREMONA),
        Real("chapel_nave", Category.CHURCHES, Source.AACHEN),
        Real("chapel_aisle", Category.CHURCHES, Source.AACHEN),
        Real("chapel_gallery", Category.CHURCHES, Source.AACHEN),
    )

    fun realOf(id: String): Real? = real.firstOrNull { it.id == id }

    /** A ready-made room, by key, which names its strings: ui_room_<key> and ui_room_<key>_detail. */
    class Room(val key: String, val category: Category, val design: RoomDesign) {
        val id: String get() = design.id()
    }

    val rooms: List<Room> = listOf(
        Room("vocal_booth", Category.SMALL, RoomDesign(2.2, 0.15, 0.35, 0.8, 50.0)),
        Room("bedroom", Category.SMALL, RoomDesign(3.6, 0.35, 0.4, 1.5, 55.0)),
        Room("home_studio", Category.SMALL, RoomDesign(4.5, 0.25, 0.55, 1.4, 60.0)),
        Room("living_room", Category.SMALL, RoomDesign(5.5, 0.5, 0.5, 2.5, 55.0)),
        Room("kitchen", Category.SMALL, RoomDesign(4.0, 0.75, 0.8, 2.0, 50.0)),
        Room("bathroom", Category.SMALL, RoomDesign(2.8, 1.0, 0.9, 1.2, 50.0)),
        Room("rehearsal_room", Category.MEDIUM, RoomDesign(8.0, 0.6, 0.5, 3.0, 60.0)),
        Room("classroom", Category.MEDIUM, RoomDesign(9.0, 0.8, 0.55, 4.0, 50.0)),
        Room("jazz_club", Category.MEDIUM, RoomDesign(12.0, 0.9, 0.4, 5.0, 60.0)),
        Room("live_room", Category.MEDIUM, RoomDesign(14.0, 1.2, 0.65, 5.0, 60.0)),
        Room("garage", Category.MEDIUM, RoomDesign(7.0, 1.4, 0.75, 3.0, 55.0)),
        Room("stairwell", Category.MEDIUM, RoomDesign(8.0, 2.2, 0.85, 4.0, 40.0)),
        Room("recital_hall", Category.LARGE, RoomDesign(22.0, 1.6, 0.55, 9.0, 50.0)),
        Room("opera_house", Category.LARGE, RoomDesign(35.0, 1.4, 0.45, 15.0, 45.0)),
        Room("concert_hall", Category.LARGE, RoomDesign(40.0, 2.0, 0.5, 18.0, 45.0)),
        Room("sports_hall", Category.LARGE, RoomDesign(30.0, 2.2, 0.7, 12.0, 50.0)),
        Room("church", Category.LARGE, RoomDesign(30.0, 2.6, 0.5, 12.0, 40.0)),
        Room("car_park", Category.LARGE, RoomDesign(45.0, 2.4, 0.6, 15.0, 50.0)),
        Room("arena", Category.LARGE, RoomDesign(80.0, 2.8, 0.45, 35.0, 40.0)),
        Room("cathedral", Category.LARGE, RoomDesign(60.0, 3.0, 0.4, 25.0, 35.0)),
    )

    /** The ready-made room [id] is, if any. */
    fun roomOf(id: String): Room? = rooms.firstOrNull { it.id == id }

    /** Library entries in [category], by id. */
    fun idsIn(category: Category, yourRooms: List<StudioRoom>, files: List<String>): List<String> = when (category) {
        Category.SPEAKERS -> Studio.BUILT_INS.map { Studio.BUILT_IN + it }
        Category.REAL, Category.CHURCHES -> real.filter { it.category == category }.map { it.id }
        Category.YOUR_ROOMS -> yourRooms.map { it.design }
        Category.YOUR_FILES -> files.map { Studio.FILE + it }
        else -> rooms.filter { it.category == category }.map { it.id }
    }
}
