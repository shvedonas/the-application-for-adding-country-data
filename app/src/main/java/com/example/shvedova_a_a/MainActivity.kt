package com.example.shvedova_a_a

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private lateinit var dbHelper: DBHelper
private var currentUserLogin = ""
private const val CHANNEL_ID = "city_channel"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        dbHelper = DBHelper(this, "mybd", null, 3)

        setContent {
            if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE)
                Horizontal()
            else
                Vertical()
        }
    }
}

class MainActivity2 : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        dbHelper = DBHelper(this, "mybd", null, 3)
        createNotificationChannel()

        setContent {
            RequestNotificationPermission()
            NavigationHost()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "City Notifications"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = "Уведомления о добавлении городов"
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}

@Composable
fun RequestNotificationPermission() {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
            onResult = { }
        )
        LaunchedEffect(Unit) {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                launcher.launch(permission)
            }
        }
    }
}

fun showCityAddedNotification(context: Context) {
    val intent = Intent(context, MainActivity2::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }

    val pendingIntent: PendingIntent = PendingIntent.getActivity(
        context, 0, intent, PendingIntent.FLAG_IMMUTABLE
    )

    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Новый город добавлен")
        .setContentText("Запись добавлена в список")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)

    with(NotificationManagerCompat.from(context)) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            notify(101, builder.build())
        }
    }
}

private fun updateCitiesFromServer(login: String) {
    try {
        val url = java.net.URL("https://raw.githubusercontent.com/Lpirskaya/JsonLab/refs/heads/master/City2025.json")
        val connection = url.openConnection() as java.net.HttpURLConnection
        connection.requestMethod = "GET"
        connection.connect()

        if (connection.responseCode == 200) {
            val reader = java.io.BufferedReader(java.io.InputStreamReader(connection.inputStream))
            val response = buildString {
                var line: String?
                while (reader.readLine().also { line = it } != null) append(line)
            }
            reader.close()
            val gson = com.google.gson.Gson()
            val type = object : com.google.gson.reflect.TypeToken<List<City>>() {}.type
            val cities = gson.fromJson<List<City>>(response, type)
            dbHelper.insertCities(cities, login)
        }
        connection.disconnect()
    } catch (e: Exception) {
        Log.e("SERVER", "Ошибка: ${e.message}")
    }
}

@Composable
fun Horizontal() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val db = dbHelper.readableDatabase

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF009688))) {
        Image(
            painter = painterResource(id = R.drawable.puti),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.width(200.dp).height(128.dp).align(Alignment.TopStart).padding(32.dp)
        )
        Column(modifier = Modifier.align(Alignment.Center)) {
            TextField(value = login, onValueChange = { login = it }, label = { Text("Login", color = if (error) Color.Red else Color.Black) }, modifier = Modifier.width(280.dp))
            Spacer(Modifier.height(6.dp))
            TextField(value = password, onValueChange = { password = it }, label = { Text("Password", color = if (error) Color.Red else Color.Black) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.width(280.dp))
        }
        Button(
            modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp),
            onClick = {
                val cursor = db.query("users", arrayOf("id"), "login = ? AND password = ?", arrayOf(login, password), null, null, null)
                val valid = cursor.count > 0
                cursor.close()
                if (valid) {
                    currentUserLogin = login
                    error = false
                    scope.launch(Dispatchers.IO) { updateCitiesFromServer(login) }
                    context.startActivity(Intent(context, MainActivity2::class.java))
                } else { error = true }
            }
        ) { Text("Log in") }
    }
}

@Composable
fun Vertical() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loginErr by remember { mutableStateOf(false) }
    var passErr by remember { mutableStateOf(false) }
    val db = dbHelper.readableDatabase

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF009688))) {
        Image(
            painter = painterResource(id = R.drawable.puti),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.width(200.dp).height(228.dp).align(Alignment.TopCenter).padding(top = 64.dp)
        )
        Column(modifier = Modifier.align(Alignment.Center)) {
            TextField(value = login, onValueChange = { loginErr = false; login = it }, label = { Text("Login") }, isError = loginErr, modifier = Modifier.width(280.dp))
            Spacer(Modifier.height(12.dp))
            TextField(value = password, onValueChange = { passErr = false; password = it }, label = { Text("Password") }, isError = passErr, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.width(280.dp))
        }
        Button(
            modifier = Modifier.align(Alignment.BottomCenter).padding(64.dp),
            onClick = {
                val cursor = db.query("users", arrayOf("id"), "login = ? AND password = ?", arrayOf(login, password), null, null, null)
                val valid = cursor.count > 0
                cursor.close()
                if (valid) {
                    currentUserLogin = login
                    scope.launch(Dispatchers.IO) { updateCitiesFromServer(login) }
                    context.startActivity(Intent(context, MainActivity2::class.java))
                } else { loginErr = true; passErr = true }
            }
        ) { Text("Log in") }
    }
}

data class City(
    val Population: Int,
    val Country: String,
    val Name: String,
    val language: String,
    val square: Int
)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LazyListScreen(isLandscape: Boolean, navController: NavHostController) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cities by remember { mutableStateOf(emptyList<City>()) }
    var showDialog by remember { mutableStateOf(false) }
    var newCity by remember { mutableStateOf(City(0, "", "", "", 0)) }

    val snackbarHostState = remember { SnackbarHostState() }

    fun refreshCities() {
        scope.launch {
            cities = withContext(Dispatchers.IO) {
                dbHelper.getCitiesByUser(currentUserLogin)
            }.sortedBy { it.Name }
        }
    }

    LaunchedEffect(Unit) { refreshCities() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    newCity = City(0, "", "", "", 0)
                    showDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Добавить")
            }
        }
    ) { innerPadding ->

        if (showDialog) {
            AlertDialog(
                onDismissRequest = {
                    showDialog = false
                    newCity = City(0, "", "", "", 0)
                },
                title = { Text("Добавить город") },
                text = {
                    Column {
                        OutlinedTextField(value = newCity.Name, onValueChange = { newCity = newCity.copy(Name = it) }, label = { Text("Город") }, keyboardOptions = KeyboardOptions.Default.copy(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = newCity.Country, onValueChange = { newCity = newCity.copy(Country = it) }, label = { Text("Страна") }, keyboardOptions = KeyboardOptions.Default.copy(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = if (newCity.Population == 0) "" else newCity.Population.toString(), onValueChange = { newCity = newCity.copy(Population = it.toIntOrNull() ?: 0) }, label = { Text("Население") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = newCity.language, onValueChange = { newCity = newCity.copy(language = it) }, label = { Text("Язык") }, keyboardOptions = KeyboardOptions.Default.copy(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = if (newCity.square == 0) "" else newCity.square.toString(), onValueChange = { newCity = newCity.copy(square = it.toIntOrNull() ?: 0) }, label = { Text("Площадь") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (newCity.Name.isBlank() || newCity.Country.isBlank()) {
                                Toast.makeText(context, "Заполните поля!", Toast.LENGTH_SHORT).show()
                                return@TextButton
                            }

                            showDialog = false

                            scope.launch {

                                val snackbarResult = snackbarHostState.showSnackbar(
                                    message = "Добавить город ${newCity.Name}?",
                                    actionLabel = "отмена",
                                    duration = SnackbarDuration.Short
                                )

                                if (snackbarResult == SnackbarResult.ActionPerformed) {

                                    Toast.makeText(context, "Город не добавлен", Toast.LENGTH_SHORT).show()
                                } else {

                                    val addedCount = withContext(Dispatchers.IO) {
                                        dbHelper.insertCities(listOf(newCity), currentUserLogin)
                                    }

                                    if (addedCount > 0) {
                                        refreshCities()
                                        showCityAddedNotification(context)
                                    } else {
                                        Toast.makeText(context, "Город уже существует!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    ) { Text("Добавить") }
                },
                dismissButton = {
                    TextButton(onClick = { showDialog = false }) { Text("Отмена") }
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF009688))
                .padding(12.dp)
        ) {
            if (cities.isNotEmpty()) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(cities) { city ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .background(Color.White)
                                .padding(8.dp)
                                .combinedClickable(
                                    onClick = { navController.navigate("cityDetail/${city.Name}") }
                                )
                        ) {
                            if (isLandscape) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Text("Город: ${city.Name}", fontSize = 18.sp)
                                    Text("Страна: ${city.Country}", fontSize = 18.sp)
                                    Text("Язык: ${city.language}", fontSize = 18.sp)
                                }
                            } else {
                                Column {
                                    Text(city.Name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    Text(city.Country)
                                    Text(city.language)
                                }
                            }
                        }
                    }
                }
            } else {
                Text("Нет данных", color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
fun CityDetailScreen(cityName: String, navController: NavHostController) {
    var city by remember { mutableStateOf<City?>(null) }
    LaunchedEffect(cityName) {
        city = withContext(Dispatchers.IO) {
            dbHelper.getCitiesByUser(currentUserLogin).find { it.Name == cityName }
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF009688))) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = city?.Name ?: "Город не найден", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(100.dp))
            Column(modifier = Modifier.fillMaxWidth().background(Color.White).padding(24.dp)) {
                DetailRow("Страна:", city?.Country ?: "-")
                DetailRow("Язык:", city?.language ?: "-")
                DetailRow("Население:", city?.Population?.toString() ?: "-")
                DetailRow("Площадь:", "${city?.square ?: "-"} км²")
            }
        }
    }
}

@Composable
fun DetailRow(text1: String, text2: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text1, fontWeight = FontWeight.Bold)
        Text(text2)
    }
}

@Composable
fun NavigationHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "cityList") {
        composable("cityList") {
            val isL = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            LazyListScreen(isLandscape = isL, navController = nav)
        }
        composable("cityDetail/{cityName}") { backStackEntry ->
            val name = backStackEntry.arguments?.getString("cityName") ?: ""
            CityDetailScreen(cityName = name, navController = nav)
        }
    }
}