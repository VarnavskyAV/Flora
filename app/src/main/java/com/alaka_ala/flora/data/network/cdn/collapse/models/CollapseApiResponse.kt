package com.alaka_ala.flora.data.network.cdn.collapse.models

import com.google.gson.annotations.SerializedName

data class CollapseApiResponse(
    @SerializedName("total")
    val total : Int,
    @SerializedName("prev_page")
    val prevPage : Int?,
    @SerializedName("next_page")
    val nextPage : Int?,
    @SerializedName("results")
    val results : List<ResponseItem>
)

data class ResponseItem(
    @SerializedName("id")
    val id : Int,
    @SerializedName("name")
    val name : String,
    @SerializedName("type")
    val type : String, // film, series и другие (надо выяснять какие есть)
    @SerializedName("age")
    val age : String, // 18+
    val quality : String, // FHD (1080p)
    @SerializedName("origin_name")
    val originName : String,
    @SerializedName("year")
    val year : Int,
    @SerializedName("activate_time")
    val activateTime : String,
    @SerializedName("imdb")
    val imdb : String,
    @SerializedName("imdb_id")
    val imdbId : String,
    @SerializedName("kinopoisk")
    val kinopoisk : String,
    @SerializedName("kinopoisk_id")
    val kinopoiskId : String,
    @SerializedName("world_art")
    val worldArt : String,
    @SerializedName("world_art_id")
    val worldArtId : String,
    @SerializedName("iframe_url")
    val iframeUrl : String,
    @SerializedName("trailer")
    val trailer : String,
    @SerializedName("poster")
    val poster : String,
    @SerializedName("genre")
    val genre : Map<String, String>,
    @SerializedName("country")
    val country : Map<String, String>,
    @SerializedName("collection")
    val collection : Map<String, String>,

    // Поля актуальные для сериалов
    @SerializedName("serial_status")
    val serialStatus : String?,
    @SerializedName("seasons")
    val seasons : List<SeasonItem>?
)

data class SeasonItem(
    val poster : String,
    @SerializedName("iframe_url")
    val iframeUrl : String,
    val season : Int,
    val episodes : List<EpisodeItem>
)

data class EpisodeItem(
    val episode : Int,
    @SerializedName("iframe_url")
    val iframeUrl : String
)




// Пример ответа от API на фильм (kinopoisk id 666):
/**
 * {
 *     "total": 1,
 *     "prev_page": null,
 *     "next_page": null,
 *     "results": [
 *         {
 *             "id": 334,
 *             "name": "Форсаж",
 *             "type": "film",
 *             "age": "16+",
 *             "quality": "FHD (1080p)",
 *             "origin_name": "The Fast and the Furious",
 *             "year": 2001,
 *             "activate_time": "2018-06-08 11:31:16",
 *             "imdb": "6.8",
 *             "imdb_id": "0232500",
 *             "kinopoisk": "7.7",
 *             "kinopoisk_id": "666",
 *             "world_art": null,
 *             "world_art_id": null,
 *             "iframe_url": "https://api.datavex.ws/embed/movie/334",
 *             "trailer": "https://api.datavex.ws/embed/trailer/334?number=1",
 *             "poster": "https://img.imgilall.me/movies/franchise/3/3/4/0/0/0/0/0/0/0/610x900_334.jpg",
 *             "genre": {
 *                 "25": "Криминал",
 *                 "17": "Боевик",
 *                 "13": "Триллер",
 *                 "10": "Зарубежный"
 *             },
 *             "country": {
 *                 "1": "США",
 *                 "20": "Германия"
 *             },
 *             "collection": {
 *                 "94": "Про гонки"
 *             }
 *         }
 *     ]
 * }
 * */

// Пример ответа для Сериала
/**
 * {
 *     "total": 1,
 *     "prev_page": null,
 *     "next_page": null,
 *     "results": [
 *         {
 *             "id": 1,
 *             "name": "Игра престолов",
 *             "type": "series",
 *             "age": "18+",
 *             "quality": "FHD (1080p)",
 *             "origin_name": "Game of Thrones",
 *             "year": 2011,
 *             "activate_time": "2018-05-10 14:54:11",
 *             "imdb": "9.2",
 *             "imdb_id": "0944947",
 *             "kinopoisk": "9.0",
 *             "kinopoisk_id": "464963",
 *             "world_art": null,
 *             "world_art_id": null,
 *             "iframe_url": "https://api.datavex.ws/embed/movie/1",
 *             "trailer": "https://api.datavex.ws/embed/trailer/1?number=1",
 *             "poster": "https://img.imgilall.me/movies/franchise/1/0/0/0/0/0/0/0/0/0/610x900_1.jpg",
 *             "genre": {
 *                 "9": "Приключения",
 *                 "6": "Фэнтези",
 *                 "41": "Блокбастер",
 *                 "36": "Мистический",
 *                 "17": "Боевик",
 *                 "10": "Зарубежный",
 *                 "8": "Мелодрама",
 *                 "7": "Драма"
 *             },
 *             "country": {
 *                 "1": "США",
 *                 "2": "Великобритания"
 *             },
 *             "collection": {
 *                 "5": "С наградами",
 *                 "51": "Про зомби",
 *                 "14": "Для взрослых",
 *                 "59": "Про ведьм",
 *                 "97": "HBO",
 *                 "99": "Про драконов"
 *             },
 *             "serial_status": "offline",
 *             "seasons": [
 *                 {
 *                     "poster": "https://img.imgilall.me/movies/season/1/0/0/0/0/0/0/0/0/0/610x900_1.jpg",
 *                     "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1",
 *                     "season": 1,
 *                     "episodes": [
 *                         {
 *                             "episode": 1,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=1"
 *                         },
 *                         {
 *                             "episode": 2,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=2"
 *                         },
 *                         {
 *                             "episode": 3,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=3"
 *                         },
 *                         {
 *                             "episode": 4,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=4"
 *                         },
 *                         {
 *                             "episode": 5,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=5"
 *                         },
 *                         {
 *                             "episode": 6,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=6"
 *                         },
 *                         {
 *                             "episode": 7,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=7"
 *                         },
 *                         {
 *                             "episode": 8,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=8"
 *                         },
 *                         {
 *                             "episode": 9,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=9"
 *                         },
 *                         {
 *                             "episode": 10,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=1&episode=10"
 *                         }
 *                     ]
 *                 },
 *                 {
 *                     "poster": "https://img.imgilall.me/movies/season/2/0/0/0/0/0/0/0/0/0/610x900_2.jpg",
 *                     "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2",
 *                     "season": 2,
 *                     "episodes": [
 *                         {
 *                             "episode": 1,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=1"
 *                         },
 *                         {
 *                             "episode": 2,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=2"
 *                         },
 *                         {
 *                             "episode": 3,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=3"
 *                         },
 *                         {
 *                             "episode": 4,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=4"
 *                         },
 *                         {
 *                             "episode": 5,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=5"
 *                         },
 *                         {
 *                             "episode": 6,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=6"
 *                         },
 *                         {
 *                             "episode": 7,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=7"
 *                         },
 *                         {
 *                             "episode": 8,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=8"
 *                         },
 *                         {
 *                             "episode": 9,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=9"
 *                         },
 *                         {
 *                             "episode": 10,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=2&episode=10"
 *                         }
 *                     ]
 *                 },
 *                 {
 *                     "poster": "https://img.imgilall.me/movies/season/3/0/0/0/0/0/0/0/0/0/610x900_3.jpg",
 *                     "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3",
 *                     "season": 3,
 *                     "episodes": [
 *                         {
 *                             "episode": 1,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=1"
 *                         },
 *                         {
 *                             "episode": 2,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=2"
 *                         },
 *                         {
 *                             "episode": 3,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=3"
 *                         },
 *                         {
 *                             "episode": 4,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=4"
 *                         },
 *                         {
 *                             "episode": 5,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=5"
 *                         },
 *                         {
 *                             "episode": 6,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=6"
 *                         },
 *                         {
 *                             "episode": 7,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=7"
 *                         },
 *                         {
 *                             "episode": 8,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=8"
 *                         },
 *                         {
 *                             "episode": 9,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=9"
 *                         },
 *                         {
 *                             "episode": 10,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=3&episode=10"
 *                         }
 *                     ]
 *                 },
 *                 {
 *                     "poster": "https://img.imgilall.me/movies/season/4/0/0/0/0/0/0/0/0/0/610x900_4.jpg",
 *                     "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4",
 *                     "season": 4,
 *                     "episodes": [
 *                         {
 *                             "episode": 1,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=1"
 *                         },
 *                         {
 *                             "episode": 2,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=2"
 *                         },
 *                         {
 *                             "episode": 3,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=3"
 *                         },
 *                         {
 *                             "episode": 4,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=4"
 *                         },
 *                         {
 *                             "episode": 5,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=5"
 *                         },
 *                         {
 *                             "episode": 6,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=6"
 *                         },
 *                         {
 *                             "episode": 7,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=7"
 *                         },
 *                         {
 *                             "episode": 8,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=8"
 *                         },
 *                         {
 *                             "episode": 9,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=9"
 *                         },
 *                         {
 *                             "episode": 10,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=4&episode=10"
 *                         }
 *                     ]
 *                 },
 *                 {
 *                     "poster": "https://img.imgilall.me/movies/season/5/0/0/0/0/0/0/0/0/0/610x900_5.jpg",
 *                     "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5",
 *                     "season": 5,
 *                     "episodes": [
 *                         {
 *                             "episode": 1,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=1"
 *                         },
 *                         {
 *                             "episode": 2,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=2"
 *                         },
 *                         {
 *                             "episode": 3,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=3"
 *                         },
 *                         {
 *                             "episode": 4,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=4"
 *                         },
 *                         {
 *                             "episode": 5,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=5"
 *                         },
 *                         {
 *                             "episode": 6,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=6"
 *                         },
 *                         {
 *                             "episode": 7,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=7"
 *                         },
 *                         {
 *                             "episode": 8,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=8"
 *                         },
 *                         {
 *                             "episode": 9,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=9"
 *                         },
 *                         {
 *                             "episode": 10,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=5&episode=10"
 *                         }
 *                     ]
 *                 },
 *                 {
 *                     "poster": "https://img.imgilall.me/movies/season/6/0/0/0/0/0/0/0/0/0/610x900_6.jpg",
 *                     "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6",
 *                     "season": 6,
 *                     "episodes": [
 *                         {
 *                             "episode": 1,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=1"
 *                         },
 *                         {
 *                             "episode": 2,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=2"
 *                         },
 *                         {
 *                             "episode": 3,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=3"
 *                         },
 *                         {
 *                             "episode": 4,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=4"
 *                         },
 *                         {
 *                             "episode": 5,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=5"
 *                         },
 *                         {
 *                             "episode": 6,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=6"
 *                         },
 *                         {
 *                             "episode": 7,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=7"
 *                         },
 *                         {
 *                             "episode": 8,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=8"
 *                         },
 *                         {
 *                             "episode": 9,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=9"
 *                         },
 *                         {
 *                             "episode": 10,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=6&episode=10"
 *                         }
 *                     ]
 *                 },
 *                 {
 *                     "poster": "https://img.imgilall.me/movies/season/7/0/0/0/0/0/0/0/0/0/610x900_7.jpg",
 *                     "iframe_url": "https://api.datavex.ws/embed/movie/1?season=7",
 *                     "season": 7,
 *                     "episodes": [
 *                         {
 *                             "episode": 1,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=7&episode=1"
 *                         },
 *                         {
 *                             "episode": 2,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=7&episode=2"
 *                         },
 *                         {
 *                             "episode": 3,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=7&episode=3"
 *                         },
 *                         {
 *                             "episode": 4,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=7&episode=4"
 *                         },
 *                         {
 *                             "episode": 5,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=7&episode=5"
 *                         },
 *                         {
 *                             "episode": 6,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=7&episode=6"
 *                         },
 *                         {
 *                             "episode": 7,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=7&episode=7"
 *                         }
 *                     ]
 *                 },
 *                 {
 *                     "poster": "https://img.imgilall.me/movies/season/3/2/6/3/0/0/0/0/0/0/610x900_3263.jpg",
 *                     "iframe_url": "https://api.datavex.ws/embed/movie/1?season=8",
 *                     "season": 8,
 *                     "episodes": [
 *                         {
 *                             "episode": 1,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=8&episode=1"
 *                         },
 *                         {
 *                             "episode": 2,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=8&episode=2"
 *                         },
 *                         {
 *                             "episode": 3,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=8&episode=3"
 *                         },
 *                         {
 *                             "episode": 4,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=8&episode=4"
 *                         },
 *                         {
 *                             "episode": 5,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=8&episode=5"
 *                         },
 *                         {
 *                             "episode": 6,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=8&episode=6"
 *                         },
 *                         {
 *                             "episode": 7,
 *                             "iframe_url": "https://api.datavex.ws/embed/movie/1?season=8&episode=7"
 *                         }
 *                     ]
 *                 }
 *             ]
 *         }
 *     ]
 * }
 * */


