package com.hyper.medapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.hyper.medapp.data.TokenManager
import com.hyper.medapp.ui.theme.MedAppTheme
import com.hyper.medapp.viewmodel.MainViewModel

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import com.hyper.medapp.network.RetrofitInstance
import com.hyper.medapp.network.AppointmentSlot

import java.time.format.DateTimeFormatter
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.alpha

import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.material.icons.filled.*
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch

import coil.compose.AsyncImage





enum class AppScreen {
    Main, Auth, Settings, About, UploadAnalysis, DoctorAppointment, MyAppointments
}

class MainActivity : ComponentActivity() {

    private val tokenManager by lazy { TokenManager(applicationContext) }

    private val viewModel: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(tokenManager) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        RetrofitInstance.init(applicationContext)
        setContent {
            var isDarkTheme by remember { mutableStateOf(false) }
            MedAppTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MedAppContent(
                        viewModel = viewModel,
                        isDarkTheme = isDarkTheme,
                        onThemeChange = { isDarkTheme = it }
                    )
                }
            }
        }
    }
}




@Composable
fun MedAppContent(
    viewModel: MainViewModel,
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppScreen.Main.name
    var selectedLanguage by remember { mutableStateOf("Русский") }
    val snackbarHostState = remember { SnackbarHostState() }

    //Состояние для управления шторкой
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    //notificationMessage and error
    LaunchedEffect(viewModel.notificationMessage) {
        viewModel.notificationMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearNotification()
        }
    }

    LaunchedEffect(viewModel.error) {
        viewModel.error?.let {
             snackbarHostState.showSnackbar("Ошибка: $it")
        }
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true, //Проведение от левого края экрана позволяет открывать меню
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.fillMaxWidth(0.85f) // Ширина шторки
            ) {
                //Шапка шторки
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(24.dp)
                        .statusBarsPadding()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo),
                        contentDescription = "Logo",
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "LabFlow",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Пункт "Главная"
                if (currentRoute != AppScreen.Main.name) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("На главную") },
                        selected = false,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            navController.popBackStack(AppScreen.Main.name, inclusive = false)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text("Запись к врачу") },
                    selected = currentRoute == AppScreen.DoctorAppointment.name,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        if (currentRoute != AppScreen.DoctorAppointment.name) {
                            navController.navigate(AppScreen.DoctorAppointment.name)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.AddCircle, contentDescription = null) },
                    label = { Text("Анализ показателей") },
                    selected = currentRoute == AppScreen.UploadAnalysis.name,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        if (currentRoute != AppScreen.UploadAnalysis.name) {
                            navController.navigate(AppScreen.UploadAnalysis.name)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    label = { Text("О приложении") },
                    selected = currentRoute == AppScreen.About.name,
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        if (currentRoute != AppScreen.About.name) {
                            navController.navigate(AppScreen.About.name)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { paddingValues ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = paddingValues.calculateBottomPadding())
            ) {

                AppHeader(
                    accountName = viewModel.accountName,
                    avatarUrl = viewModel.userProfile?.avatar,
                    onMenuClick = {
                        // По клику запускаем анимацию открытия
                        coroutineScope.launch { drawerState.open() }
                    },
                    onAuthClick = {
                        viewModel.error = null
                        navController.navigate(AppScreen.Auth.name)
                    },
                    onSettingsClick = { navController.navigate(AppScreen.Settings.name) }
                )

                //Текущий экран
                if (currentRoute != AppScreen.Main.name) {
                    BreadcrumbsBar(
                        currentRoute = currentRoute,
                        onGoHome = {
                            navController.popBackStack(AppScreen.Main.name, inclusive = false)
                        }
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    // NavHost - переключение экранов приложения
                    NavHost(
                        navController = navController,
                        startDestination = AppScreen.Main.name
                    ) {

                        val goHome = { navController.popBackStack(AppScreen.Main.name, inclusive = false) }

                        composable(AppScreen.Main.name) {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigateToDoctor = { navController.navigate(AppScreen.DoctorAppointment.name) },
                                onNavigateToUpload = { navController.navigate(AppScreen.UploadAnalysis.name) },
                                onNavigateToAppointments = { navController.navigate(AppScreen.MyAppointments.name) }
                            )
                        }



                        composable(AppScreen.Auth.name) {
                            AuthScreen(
                                viewModel = viewModel,
                                onSuccessLogin = {
                                    navController.popBackStack()
                                },
                                onBack = { goHome() }
                            )
                        }
                        composable(AppScreen.Settings.name) {
                            SettingsScreen(
                                viewModel = viewModel,
                                isDarkTheme = isDarkTheme,
                                onThemeChange = onThemeChange,
                                selectedLanguage = selectedLanguage,
                                onLanguageChange = { selectedLanguage = it },
                                onLogout = {
                                    viewModel.logout()
                                    goHome()
                                },
                                onDeleteAccount = {
                                    goHome()
                                },
                                onBack = { goHome() }
                            )
                        }
                        composable(AppScreen.About.name) {
                            AboutScreen(
                                onBack = { goHome() }
                            )
                        }
                        composable(AppScreen.UploadAnalysis.name) {
                            AnalysisScreen(
                                viewModel = viewModel,
                                onBack = { goHome() },
                                onNavigateToDoctor = { targetSpec ->
                                    viewModel.selectedDoctor = null
                                    viewModel.selectedSlot = null
                                    viewModel.targetSpecialization = targetSpec
                                    navController.navigate(AppScreen.DoctorAppointment.name)
                                }
                            )
                        }
                        composable(AppScreen.DoctorAppointment.name) {
                            DoctorAppointmentScreen(
                                viewModel = viewModel,
                                onBack = { goHome() },
                                onSuccessBooking = { navController.popBackStack() }
                            )
                        }
                        composable(AppScreen.MyAppointments.name) {
                            MyAppointmentsScreen(
                                viewModel = viewModel,
                                onBack = { goHome() },
                                onUnauthorized = { navController.navigate(AppScreen.Auth.name) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// COMPONENTS
@Composable
fun AppHeader(
    accountName: String?,
    avatarUrl: String?,
    onMenuClick: () -> Unit,
    onAuthClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary)
            .statusBarsPadding()
            .height(64.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        //1. Кнопка меню
        IconButton(onClick = onMenuClick) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Меню",
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }

        //2. Логотип
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "App Logo",
            modifier = Modifier
                .size(40.dp)
                .padding(start = 8.dp),
            contentScale = ContentScale.Fit
        )

        Spacer(modifier = Modifier.weight(1f))

        //3. Кнопка профиля
        IconButton(
            onClick = {
                if (accountName.isNullOrEmpty()) onAuthClick() else onSettingsClick()
            }
        ) {
            if (avatarUrl != null) {
                AsyncImage(
                    model = "http://10.0.2.2:8000/$avatarUrl",//адрес сервера
                    contentDescription = "Профиль",
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Gray),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Профиль",
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
fun BreadcrumbsBar(currentRoute: String, onGoHome: () -> Unit) {
    val screenTitle = when (currentRoute) {
        AppScreen.Auth.name -> "Авторизация"
        AppScreen.Settings.name -> "Профиль и Настройки"
        AppScreen.About.name -> "О приложении"
        AppScreen.UploadAnalysis.name -> "Ввод результатов анализов"
        AppScreen.DoctorAppointment.name -> "Запись к врачу"
        AppScreen.MyAppointments.name -> "Мои записи"
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant) // Слегка выделяющийся фон
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Главная",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary, // Делаем "Главную" кликабельной на вид
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable { onGoHome() }
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )

        Text(
            text = "  /  ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )

        Text(
            text = screenTitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToDoctor: () -> Unit,
    onNavigateToUpload: () -> Unit,
    onNavigateToAppointments: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Image(
            painter = painterResource(id = R.drawable.doctor),
            contentDescription = "Medical doctor banner",
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)),
            contentScale = ContentScale.Crop
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            Text(
                text = "Cервисы",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 16.dp, top = 8.dp)
            )

            //Плитка 1) Расшифровка анализа
            HomeActionTile(
                title = "Расшифровка анализа",
                subtitle = "Проверка результатов медицинских анализов",
                icon = Icons.Default.AddCircle,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = {
                    //viewModel.clearUploadState()
                    onNavigateToUpload()
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            //Плитка 2) Записать к врачу
            HomeActionTile(
                title = "Записаться к врачу",
                subtitle = "Выбор специалиста и удобного времени",
                icon = Icons.Default.Person,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = {
                    viewModel.selectedDoctor = null
                    viewModel.selectedSlot = null
                    onNavigateToDoctor()
                }
            )

            //Плитка 3) Мои записи (если пользователь авторизован)
            if (!viewModel.accountName.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HomeActionTile(
                    title = "Мои записи",
                    subtitle = "Просмотр ваших предстоящих приемов",
                    icon = Icons.Default.DateRange,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onNavigateToAppointments
                )
            }
        }
    }
}

//Компонент "плитка"
@Composable
fun HomeActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(contentColor.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Перейти",
                tint = contentColor.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "App Logo",
            modifier = Modifier
                .size(96.dp)
                .padding(bottom = 16.dp),
            contentScale = ContentScale.Fit
        )

        Text(
            text = "О приложении",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 16.dp),
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = "LabFlow — приложение для записи на приём к врачу.\n\n" +
                    "Разработчик: Байзаков А. А.\n" +
                    "Версия: 1.0.1\n" +
                    "Владелец: Байзаков А. А.\n",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 32.dp),
            color = MaterialTheme.colorScheme.onBackground
        )

        Button(onClick = onBack) {
            Text("Назад")
        }
    }
}

@Composable
fun DoctorAppointmentScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onSuccessBooking: () -> Unit,
) {
    LaunchedEffect(Unit) {
        if (viewModel.doctorsList.isEmpty()) {
            viewModel.fetchDoctors()
        }
    }
    LaunchedEffect(viewModel.doctorsList, viewModel.targetSpecialization) {
        if (viewModel.doctorsList.isNotEmpty() && viewModel.targetSpecialization != null) {
            val autoSelectedDoc = viewModel.doctorsList.find { it.specialization == viewModel.targetSpecialization }
            if (autoSelectedDoc != null) {
                viewModel.selectedDoctor = autoSelectedDoc
            }
            viewModel.targetSpecialization = null
        }
    }

    LaunchedEffect(viewModel.selectedDoctor, viewModel.selectedDate) {
        if (viewModel.selectedDoctor != null) {
            viewModel.fetchSlots()
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                "Запись к врачу",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("Выберите врача:", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)

        var expandedDoctor by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            OutlinedButton(
                onClick = { expandedDoctor = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = viewModel.selectedDoctor?.full_name ?: "Выберите специалиста...",
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            DropdownMenu(
                expanded = expandedDoctor,
                onDismissRequest = { expandedDoctor = false },
                modifier = Modifier.fillMaxWidth(0.9f).background(MaterialTheme.colorScheme.surface)
            ) {
                viewModel.doctorsList.forEach { doctor ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(doctor.full_name, fontWeight = FontWeight.Bold)
                                Text(doctor.specialization, style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        onClick = {
                            viewModel.selectedDoctor = doctor
                            expandedDoctor = false
                        }
                    )
                }
            }
        }

        if (viewModel.selectedDoctor != null) {
            Text("Выберите дату:", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.selectedDate = viewModel.selectedDate.minusDays(1) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Previous Day",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Text(
                    text = viewModel.selectedDate.format(DateTimeFormatter.ofPattern("dd MMMM yyyy")),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                IconButton(onClick = { viewModel.selectedDate = viewModel.selectedDate.plusDays(1) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Next Day",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        if (viewModel.selectedDoctor != null) {
            Text("Доступное время:", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp))

            if (viewModel.isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (viewModel.appointmentSlots.isEmpty()) {
                Text(
                    "На эту дату нет расписания",
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(viewModel.appointmentSlots) { slot ->
                        val isSelected = viewModel.selectedSlot == slot
                        val isAvailable = slot.is_available

                        val bgColor = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            !isAvailable -> MaterialTheme.colorScheme.errorContainer
                            else -> Color(0xFFE0F2F1)
                        }

                        val contentColor = when {
                            isSelected -> Color.White
                            !isAvailable -> MaterialTheme.colorScheme.onErrorContainer
                            else -> Color(0xFF00695C)
                        }

                        Card(
                            modifier = Modifier
                                .height(50.dp)
                                .clickable(enabled = isAvailable) {
                                    viewModel.selectedSlot = slot
                                },
                            colors = CardDefaults.cardColors(containerColor = bgColor),
                            border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                val timeShort = slot.slot_time.substringBeforeLast(":")
                                Text(
                                    text = timeShort,
                                    color = contentColor,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        if (viewModel.selectedSlot != null) {
            Button(
                onClick = { viewModel.bookAppointment(onSuccessBooking) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("Занять слот")
            }
        }

        viewModel.error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
    }
}



// Экран записи к врачу
@Composable
fun MyAppointmentsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onUnauthorized: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (viewModel.accessToken.isNullOrEmpty()) {
            onUnauthorized()
        } else {
            viewModel.fetchMyAppointments(onUnauthorized)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                "Мои записи",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (viewModel.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (viewModel.myAppointmentsList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painter = painterResource(id = R.drawable.logo),
                        contentDescription = null,
                        modifier = Modifier.size(80.dp).alpha(0.5f),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "У вас пока нет записей к врачам",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(viewModel.myAppointmentsList) { slot ->
                    AppointmentCard(slot)
                }
            }
        }
    }
}


@Composable
fun AppointmentCard(slot: AppointmentSlot) {
    Card(
        elevation = CardDefaults.cardElevation(4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small)
                    .padding(8.dp)
            ) {
                Text(
                    text = slot.slot_time.substringBeforeLast(":"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = slot.slot_date, // год-месяц-день
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column {
                Text(
                    text = "Врач:",
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(
                    text = slot.doctor_name ?: "Неизвестный врач",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Запись подтверждена",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF4CAF50)
                )
            }
        }
    }
}


@Composable
fun BloodAnalysisScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateToDoctor: () -> Unit
) {
    // Состояния для полей ввода в приложений
    var hemoglobin by remember { mutableStateOf("") }
    var erythrocytes by remember { mutableStateOf("") }
    var leukocytes by remember { mutableStateOf("") }
    var platelets by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                text = "Общий анализ крови",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Поля ввода
        OutlinedTextField(
            value = hemoglobin,
            onValueChange = { hemoglobin = it },
            label = { Text("Гемоглобин (Hb)") },
            suffix = { Text("г/л") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = erythrocytes,
            onValueChange = { erythrocytes = it },
            label = { Text("Эритроциты (RBC)") },
            suffix = { Text("10^12/л") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = leukocytes,
            onValueChange = { leukocytes = it },
            label = { Text("Лейкоциты (WBC)") },
            suffix = { Text("10^9/л") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = platelets,
            onValueChange = { platelets = it },
            label = { Text("Тромбоциты (PLT)") },
            suffix = { Text("10^9/л") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        )

        Button(
            onClick = {
                val hb = hemoglobin.toFloatOrNull() ?: 0f
                val rbc = erythrocytes.toFloatOrNull() ?: 0f
                val wbc = leukocytes.toFloatOrNull() ?: 0f
                val plt = platelets.toFloatOrNull() ?: 0f
                viewModel.analyzeBlood(hb, rbc, wbc, plt)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !viewModel.isLoading
        ) {
            Text(if (viewModel.isLoading) "Анализируем..." else "Проанализировать")
        }

        viewModel.error?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }

        // Блок результата
        viewModel.bloodTestResult?.let { result ->
            Spacer(modifier = Modifier.height(24.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (result.status == "ok") Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (result.status == "ok") "Все отлично!" else "Внимание!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (result.status == "ok") Color(0xFF2E7D32) else Color(0xFFC62828)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = result.message, color = Color.Black)

                    if (result.needs_doctor) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onNavigateToDoctor,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Записаться к врачу")
                        }
                    }
                }
            }
        }
    }
}






