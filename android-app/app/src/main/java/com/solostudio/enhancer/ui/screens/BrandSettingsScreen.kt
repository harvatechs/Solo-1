package com.solostudio.enhancer.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.solostudio.enhancer.model.BrandConfig

private val SEED_PRESETS = listOf(
    "Studio Indigo" to "#4E3FE0",
    "Cobalt Wave" to "#1B6EF3",
    "Deep Teal" to "#0F766E",
    "Crimson Velvet" to "#B91C1C",
    "Plum Broadcast" to "#7E22CE",
    "Forest Slate" to "#15803D"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrandSettingsScreen(
    brand: BrandConfig,
    onUpdateBrand: (BrandConfig) -> Unit,
    onSaveBrand: (BrandConfig) -> Unit,
    onResetBrand: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("White-Label Brand Customizer", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Customize brand name, monogram, Material Design 3 seed palette, and appearance in real time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = brand.brandName,
                        onValueChange = { onUpdateBrand(brand.copy(brandName = it)) },
                        label = { Text("Brand Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = brand.monogram,
                        onValueChange = { onUpdateBrand(brand.copy(monogram = it.take(6))) },
                        label = { Text("Monogram (1–6 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = brand.tagline,
                        onValueChange = { onUpdateBrand(brand.copy(tagline = it)) },
                        label = { Text("Tagline") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = brand.modelLabel,
                        onValueChange = { onUpdateBrand(brand.copy(modelLabel = it)) },
                        label = { Text("Engine Attribution Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Material 3 Seed Color", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SEED_PRESETS.forEach { (name, hex) ->
                            val selected = brand.seedColorHex.equals(hex, ignoreCase = true)
                            val swatchColor = Color(android.graphics.Color.parseColor(hex))
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { onUpdateBrand(brand.copy(seedColorHex = hex)) }
                                    .padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = name, tint = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    Text("Appearance", style = MaterialTheme.typography.labelLarge)
                    val modes = listOf("light" to "Light", "dark" to "Dark", "system" to "System")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { idx, (key, label) ->
                            SegmentedButton(
                                selected = brand.themeMode.equals(key, ignoreCase = true),
                                onClick = { onUpdateBrand(brand.copy(themeMode = key)) },
                                shape = SegmentedButtonDefaults.itemShape(idx, modes.size)
                            ) {
                                Text(label)
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Use wallpaper colors instead of brand seed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = brand.useDynamicColor,
                                onCheckedChange = { onUpdateBrand(brand.copy(useDynamicColor = it)) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Engine Badge", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = brand.showModelBadge,
                            onCheckedChange = { onUpdateBrand(brand.copy(showModelBadge = it)) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onResetBrand,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset")
                        }
                        Button(
                            onClick = { onSaveBrand(brand) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Brand")
                        }
                    }
                }
            }
        }
    }
}
