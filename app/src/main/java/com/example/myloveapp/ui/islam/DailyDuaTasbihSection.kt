package com.example.myloveapp.ui.islam

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myloveapp.ui.theme.IslamicBlue
import com.example.myloveapp.ui.theme.IslamicGold
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class DailyDua(
    val title: String,
    val arabic: String,
    val transliteration: String,
    val meaning: String,
    val source: String
)

private val dailyDuas = listOf(
    DailyDua(
        "A good in this life and the Hereafter",
        "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
        "Rabbana atina fid-dunya hasanatan wa fil-akhirati hasanatan wa qina adhaban-nar.",
        "Our Lord, grant us good in this world and good in the Hereafter, and protect us from the punishment of the Fire.",
        "Qur'an 2:201"
    ),
    DailyDua(
        "Seeking forgiveness",
        "رَبَّنَا ظَلَمْنَا أَنْفُسَنَا وَإِنْ لَمْ تَغْفِرْ لَنَا وَتَرْحَمْنَا لَنَكُونَنَّ مِنَ الْخَاسِرِينَ",
        "Rabbana zalamna anfusana wa illam taghfir lana wa tarhamna lanakunanna minal-khasirin.",
        "Our Lord, we have wronged ourselves. If You do not forgive us and have mercy upon us, we will surely be among the losers.",
        "Qur'an 7:23"
    ),
    DailyDua(
        "Asking for well-being",
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْعَفْوَ وَالْعَافِيَةَ فِي الدُّنْيَا وَالْآخِرَةِ",
        "Allahumma inni as'alukal-'afwa wal-'afiyata fid-dunya wal-akhirah.",
        "O Allah, I ask You for pardon and well-being in this world and the Hereafter.",
        "Sunan Ibn Majah 3871"
    ),
    DailyDua(
        "Help with remembrance and worship",
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ",
        "Allahumma a'inni 'ala dhikrika wa shukrika wa husni 'ibadatik.",
        "O Allah, help me to remember You, thank You, and worship You well.",
        "Sunan Abi Dawud 1522"
    )
)

private data class TasbihOption(val label: String, val arabic: String, val target: Int = 100)

private val tasbihOptions = listOf(
    TasbihOption("SubhanAllah", "سُبْحَانَ اللَّهِ"),
    TasbihOption("Alhamdulillah", "الْحَمْدُ لِلَّهِ"),
    TasbihOption("Allahu Akbar", "اللَّهُ أَكْبَرُ"),
    TasbihOption("La ilaha illallah", "لَا إِلَٰهَ إِلَّا اللَّهُ"),
    TasbihOption("SubhanAllahi wa bihamdihi", "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ")
)

private fun todayDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

private fun dailyDuaIndex(dateKey: String): Int {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(dateKey) ?: return 0
    val calendar = Calendar.getInstance().apply { time = date }
    val dayNumber = calendar.get(Calendar.YEAR).toLong() * 366L + calendar.get(Calendar.DAY_OF_YEAR)
    return Math.floorMod(dayNumber, dailyDuas.size.toLong()).toInt()
}

@Composable
fun DailyDuaTasbihSection() {
    val context = LocalContext.current
    var activeDate by remember { mutableStateOf(todayDateKey()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            activeDate = todayDateKey()
        }
    }
    var selectedDua by remember(activeDate) { mutableIntStateOf(dailyDuaIndex(activeDate)) }
    var selectedTasbih by remember { mutableIntStateOf(0) }
    val preferences = remember { context.getSharedPreferences("daily_dhikr", Context.MODE_PRIVATE) }
    val counterKey = "count_${activeDate}_${tasbihOptions[selectedTasbih].label}"
    var count by remember(counterKey) { mutableIntStateOf(preferences.getInt(counterKey, 0)) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Daily duas & dhikr", style = MaterialTheme.typography.titleLarge, color = IslamicBlue, fontWeight = FontWeight.Bold)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Dua of the day", style = MaterialTheme.typography.titleMedium, color = IslamicBlue, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { selectedDua = (selectedDua - 1 + dailyDuas.size) % dailyDuas.size }) { Text("Previous") }
                    Text("${selectedDua + 1} / ${dailyDuas.size}", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = IslamicBlue)
                    OutlinedButton(onClick = { selectedDua = (selectedDua + 1) % dailyDuas.size }) { Text("Next") }
                }
                val dua = dailyDuas[selectedDua]
                Text(dua.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = IslamicBlue)
                Text(dua.arabic, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), textAlign = TextAlign.Center, fontSize = 25.sp, lineHeight = 42.sp, color = IslamicBlue)
                Text(dua.transliteration, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(dua.meaning, style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
                Text(dua.source, style = MaterialTheme.typography.labelMedium, color = IslamicGold)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Tasbih counter", style = MaterialTheme.typography.titleMedium, color = IslamicBlue, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
                tasbihOptions.forEachIndexed { index, option ->
                    OutlinedButton(
                        onClick = {
                            activeDate = todayDateKey()
                            selectedTasbih = index
                            val key = "count_${activeDate}_${option.label}"
                            count = preferences.getInt(key, 0)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (selectedTasbih == index) "✓  ${option.label}" else option.label)
                    }
                }
                val option = tasbihOptions[selectedTasbih]
                Text(option.arabic, fontSize = 27.sp, color = IslamicBlue, textAlign = TextAlign.Center, lineHeight = 42.sp)
                Text(count.toString(), fontSize = 42.sp, fontWeight = FontWeight.Bold, color = IslamicBlue)
                Text("Daily count · resets by date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = {
                        activeDate = todayDateKey()
                        val key = "count_${activeDate}_${option.label}"
                        count = preferences.getInt(key, 0) + 1
                        preferences.edit().putInt(key, count).apply()
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text("Count +1", fontSize = 17.sp) }
                OutlinedButton(
                    onClick = {
                        activeDate = todayDateKey()
                        val key = "count_${activeDate}_${option.label}"
                        count = 0
                        preferences.edit().putInt(key, 0).apply()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Reset this dhikr") }
                if (option.label == "SubhanAllahi wa bihamdihi") {
                    Text("A report in Sahih al-Bukhari (6405) mentions saying this 100 times in a day.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
