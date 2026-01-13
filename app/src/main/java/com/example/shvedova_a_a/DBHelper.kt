package com.example.shvedova_a_a

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBHelper(
    context: Context,
    name: String?,
    factory: SQLiteDatabase.CursorFactory?,
    version: Int
) : SQLiteOpenHelper(context, name, factory, version) {

    override fun onCreate(db: SQLiteDatabase?) {
        db?.execSQL(
            "CREATE TABLE users (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "login TEXT, " +
                    "password TEXT);"
        )

        db?.execSQL(
            "CREATE TABLE cities (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT, " +
                    "country TEXT, " +
                    "population INTEGER, " +
                    "language TEXT, " +
                    "square INTEGER, " +
                    "user_login TEXT);"
        )

        val users = listOf(
            "a@mail.ru" to "1",
            "b@mail.ru" to "2",
            "c@mail.ru" to "3",
            "d@mail.ru" to "4",
            "e@mail.ru" to "5"
        )

        for (user in users) {
            val cv = ContentValues()
            cv.put("login", user.first)
            cv.put("password", user.second)
            db?.insert("users", null, cv)
        }
    }

    fun insertCities(cities: List<City>, userLogin: String): Int {
        val db = writableDatabase
        var addedCount = 0

        for (city in cities) {
            val cursor = db.query(
                "cities",
                arrayOf("id"),
                "LOWER(name) = LOWER(?) AND user_login = ?",
                arrayOf(city.Name, userLogin),
                null, null, null
            )

            val exists = cursor.count > 0
            cursor.close()

            if (!exists) {
                val cv = ContentValues()
                cv.put("name", city.Name)
                cv.put("country", city.Country)
                cv.put("population", city.Population)
                cv.put("language", city.language)
                cv.put("square", city.square)
                cv.put("user_login", userLogin)

                val result = db.insert("cities", null, cv)
                if (result != -1L) {
                    addedCount++
                }
            }
        }
        return addedCount
    }

    fun getCitiesByUser(userLogin: String): List<City> {
        val db = readableDatabase
        val cities = mutableListOf<City>()

        val cursor = db.query(
            "cities",
            arrayOf("name", "country", "population", "language", "square"),
            "user_login = ?",
            arrayOf(userLogin),
            null, null,
            "name ASC"
        )

        while (cursor.moveToNext()) {
            val city = City(
                Population = cursor.getInt(cursor.getColumnIndexOrThrow("population")),
                Country = cursor.getString(cursor.getColumnIndexOrThrow("country")),
                Name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                language = cursor.getString(cursor.getColumnIndexOrThrow("language")),
                square = cursor.getInt(cursor.getColumnIndexOrThrow("square"))
            )
            cities.add(city)
        }
        cursor.close()
        return cities
    }

    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        if (oldVersion < newVersion) {
            db?.execSQL("DROP TABLE IF EXISTS users")
            db?.execSQL("DROP TABLE IF EXISTS cities")
            onCreate(db)
        }
    }
}