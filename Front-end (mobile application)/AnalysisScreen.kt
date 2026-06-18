package com.hyper.medapp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hyper.medapp.viewmodel.MainViewModel

// Структура описания полей анализов
data class TestParameter(val id: String, val label: String, val unit: String)
data class TestCategory(val id: String, val title: String, val params: List<TestParameter>)

val TEST_CATEGORIES = listOf(
    TestCategory("cbc", "Общий анализ крови", listOf(
        TestParameter("hemoglobin", "Гемоглобин", "г/л"),
        TestParameter("leukocytes", "Лейкоциты", "10^9/л")
    )),
    TestCategory("lipid", "Липидный профиль (Липидограмма)", listOf(
        TestParameter("cholesterol", "Общий холестерин", "ммоль/л"),
        TestParameter("ldl", "ЛПНП («плохой»)", "ммоль/л"),
        TestParameter("hdl", "ЛПВП («хороший»)", "ммоль/л"),
        TestParameter("triglycerides", "Триглицериды", "ммоль/л")
    )),
    TestCategory("biochem", "Биохимический анализ", listOf(
        TestParameter("total_protein", "Общий белок", "г/л"),
        TestParameter("alt", "АЛТ (Печень)", "Ед/л"),
        TestParameter("ast", "АСТ (Печень/Сердце)", "Ед/л")
    ))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateToDoctor: (String?) -> Unit
) {
    var age by remember(viewModel.userProfile) {
        mutableStateOf(viewModel.calculateAge(viewModel.userProfile?.birthDate))
    }
    var gender by remember(viewModel.userProfile) {
        mutableStateOf(viewModel.userProfile?.gender ?: "male")
    }
    var selectedCategory by remember { mutableStateOf(TEST_CATEGORIES[0]) }
    var expandedCategory by remember { mutableStateOf(false) }
    var inputValues by remember { mutableStateOf(mapOf<String, String>()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        //Шапка
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "Анализ показателей",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        //Выбор типа анализа
        ExposedDropdownMenuBox(
            expanded = expandedCategory,
            onExpandedChange = { expandedCategory = !expandedCategory }
        ) {
            OutlinedTextField(
                value = selectedCategory.title,
                onValueChange = {},
                readOnly = true,
                label = { Text("Тип анализа") },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expandedCategory, onDismissRequest = { expandedCategory = false }) {
                TEST_CATEGORIES.forEach { category ->
                    DropdownMenuItem(
                        text = { Text(category.title) },
                        onClick = {
                            selectedCategory = category
                            inputValues = emptyMap()
                            expandedCategory = false
                            viewModel.testResult = null
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        //Пол и Возраст
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedTextField(
                value = age,
                onValueChange = { age = it },
                label = { Text("Возраст") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )

            //Переключатель пола
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                RadioButton(selected = gender == "male", onClick = { gender = "male" })
                Text("М")
                Spacer(modifier = Modifier.width(8.dp))
                RadioButton(selected = gender == "female", onClick = { gender = "female" })
                Text("Ж")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(16.dp))

        selectedCategory.params.forEach { param ->
            OutlinedTextField(
                value = inputValues[param.id] ?: "",
                onValueChange = { newValue ->
                    inputValues = inputValues.toMutableMap().apply { put(param.id, newValue) }
                },
                label = { Text(param.label) },
                suffix = { Text(param.unit) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        //Кнопка "Отправить анализ"
        Button(
            onClick = {
                val parsedParams = inputValues.mapValues { it.value.toFloatOrNull() ?: 0f }
                viewModel.analyzeTest(selectedCategory.id, age.toIntOrNull() ?: 30, gender, parsedParams)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !viewModel.isLoading
        ) {
            Text("Отправить на анализ")
        }

        //Блок с результатами
        viewModel.testResult?.let { result ->
            Spacer(modifier = Modifier.height(24.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when (result.status) {
                        "ok" -> Color(0xFFE8F5E9)      // Зеленый - нормальный
                        "warning" -> Color(0xFFFFF3E0) // Оранжевый - с незначительными отклонениями
                        else -> Color(0xFFFFEBEE)      // Красный - критические значения
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {

                    result?.processingTimeMs?.let { timeMs ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 16.dp)
                                .background(
                                    color = Color.LightGray.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Время работы алгоритма: $timeMs мс",
                                color = Color.DarkGray,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = when (result.status) {
                            "ok" -> Color(0xFF2E7D32)
                            "warning" -> Color(0xFFE65100)
                            else -> Color(0xFFC62828)
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Детальный анализ:", fontWeight = FontWeight.Bold)

                    result.results.forEach { param ->
                        val paramColor = when (param.status) {
                            "normal" -> Color(0xFF2E7D32)
                            "warning" -> Color(0xFFF57C00)
                            else -> Color(0xFFD32F2F)
                        }

                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(
                                text = "${param.parameter_name}: ${param.user_value} (Норма: ${param.normal_range})",
                                fontWeight = FontWeight.SemiBold,
                                color = paramColor
                            )
                            if (param.status != "normal") {
                                Text(
                                    text = "↳ ${param.interpretation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = paramColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }

                    if (result.recommended_specialists.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Рекомендуемые специалисты: ${result.recommended_specialists.joinToString(", ")}",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC62828)
                        )
                    }

                    if (result.needs_doctor) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val targetSpec = result.recommended_specialists.firstOrNull()
                                onNavigateToDoctor(targetSpec)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Записаться к специалисту")
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

