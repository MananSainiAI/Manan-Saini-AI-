package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AssistantPersona
import com.example.data.UserPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.components.FluidMembraneSandbox
import com.example.ui.components.HolographicOrbBadge
import com.example.ui.components.HolographicSphere
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MotionTilt
import com.example.ui.components.SphereActivityState
import com.example.ui.components.WebGlHolographicSphere
import com.example.ui.components.WebGlPreset
import com.example.ui.components.WebGlSourceCodeDialog
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassStrokeCyan
import com.example.ui.theme.GlassStrokeSubtle
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloIce
import com.example.ui.theme.HoloMint
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CoreScreen(
    preferences: UserPreferences,
    userEmail: String?,
    userPhotoUrl: String?,
    tilt: MotionTilt,
    onSelectPersona: (AssistantPersona) -> Unit,
    onSaveCustomInstruction: (String) -> Unit,
    onToggleMotionPhysics: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onChangeLightingIntensity: (Float) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sphereEnergy by remember { mutableFloatStateOf(0.15f) }
    var useWebGlEngine by remember { mutableStateOf(true) }
    var selectedPreset by remember { mutableStateOf(WebGlPreset.PRISMATIC) }
    var showCodeDialog by remember { mutableStateOf(false) }
    var fluidVelocity by remember { mutableFloatStateOf(0f) }
    var customDraft by remember(preferences.customInstruction) {
        mutableStateOf(preferences.customInstruction)
    }
    var lightingDraft by remember(preferences.lightingIntensity) {
        mutableFloatStateOf(preferences.lightingIntensity.toFloat())
    }

    if (showCodeDialog) {
        WebGlSourceCodeDialog(onDismiss = { showCodeDialog = false })
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Core Lab",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HoloIce
                )
                Text(
                    text = "Tune physics, lighting, and AI personality",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }

        // Interactive 3D & WebGL Holographic Sphere Playground
        item {
            LiquidGlassSurface(
                tilt = tilt,
                lightingIntensity = lightingDraft,
                shape = RoundedCornerShape(30.dp),
                elevated = true,
                contentPadding = 16.dp,
                interactiveRipple = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Engine switcher segmented toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x16FFFFFF))
                            .border(1.dp, GlassStrokeSubtle, RoundedCornerShape(18.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EngineToggleChip(
                            label = "WebGL GLSL",
                            selected = useWebGlEngine,
                            onClick = { useWebGlEngine = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("engine_toggle_webgl")
                        )
                        EngineToggleChip(
                            label = "Native 3D",
                            selected = !useWebGlEngine,
                            onClick = { useWebGlEngine = false },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("engine_toggle_native")
                        )
                    }

                    if (useWebGlEngine) {
                        WebGlHolographicSphere(
                            tilt = tilt,
                            preset = selectedPreset,
                            lightingIntensity = lightingDraft,
                            energy = sphereEnergy,
                            size = 248.dp
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(WebGlPreset.entries) { preset ->
                                val isSelected = preset == selectedPreset
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isSelected) HoloCyan.copy(alpha = 0.24f) else Color(0x14FFFFFF)
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) GlassStrokeCyan else GlassStrokeSubtle,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable { selectedPreset = preset }
                                        .padding(horizontal = 14.dp)
                                        .testTag("webgl_preset_${preset.name.lowercase()}")
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) HoloIce else InkSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { showCodeDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("view_webgl_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = HoloCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CSS / GLSL Code",
                                color = HoloIce,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        HolographicSphere(
                            tilt = tilt,
                            size = 240.dp,
                            activityState = if (sphereEnergy > 0.45f) {
                                SphereActivityState.STREAMING
                            } else {
                                SphereActivityState.IDLE
                            },
                            lightingIntensity = lightingDraft,
                            hapticsEnabled = preferences.hapticsEnabled,
                            onEnergyChanged = { sphereEnergy = it }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TelemetryChip(
                            label = "TILT X",
                            value = String.format(Locale.US, "%.2f", tilt.x)
                        )
                        TelemetryChip(
                            label = "TILT Y",
                            value = String.format(Locale.US, "%.2f", tilt.y)
                        )
                        TelemetryChip(
                            label = "ENGINE",
                            value = if (useWebGlEngine) selectedPreset.label.uppercase(Locale.US) else "${(sphereEnergy * 100).roundToInt()}%"
                        )
                    }
                }
            }
        }

        // Interactive Fingertip Fluid Physics Membrane Sandbox
        item {
            LiquidGlassSurface(
                tilt = tilt,
                lightingIntensity = lightingDraft,
                accentColor = HoloMint,
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                contentPadding = 16.dp,
                interactiveRipple = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = null,
                                tint = HoloCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "FLUID PHYSICS LAB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HoloCyan
                                )
                                Text(
                                    text = "Drag or flick the liquid membrane",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                        TelemetryChip(
                            label = "VELOCITY",
                            value = "${(fluidVelocity * 100).roundToInt()}%"
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0x28050A18))
                            .border(1.dp, GlassStrokeSubtle, RoundedCornerShape(22.dp))
                            .testTag("fluid_membrane_sandbox")
                    ) {
                        FluidMembraneSandbox(
                            tilt = tilt,
                            lightingIntensity = lightingDraft,
                            modifier = Modifier.fillMaxSize(),
                            onVelocityChanged = { fluidVelocity = it }
                        )
                    }
                }
            }
        }

        // Assistant Persona Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ASSISTANT PERSONA",
                    style = MaterialTheme.typography.labelSmall,
                    color = HoloCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(AssistantPersona.entries) { persona ->
                        val selected = preferences.personaEnum == persona
                        LiquidGlassSurface(
                            onClick = { onSelectPersona(persona) },
                            tilt = tilt,
                            lightingIntensity = if (selected) lightingDraft else lightingDraft * 0.55f,
                            accentColor = if (selected) HoloCyan else HoloViolet,
                            elevated = selected,
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = 14.dp,
                            modifier = Modifier.testTag("persona_chip_${persona.wireValue.lowercase()}")
                        ) {
                            Column {
                                Text(
                                    text = persona.label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) HoloIce else InkPrimary
                                )
                                Text(
                                    text = persona.tagline,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) HoloCyan else InkMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Liquid Glass Physics & Lighting Settings
        item {
            LiquidGlassSurface(
                tilt = tilt,
                lightingIntensity = lightingDraft,
                shape = RoundedCornerShape(26.dp),
                contentPadding = 18.dp,
                interactiveRipple = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "LIQUID GLASS & MOTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloCyan
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sensors,
                                contentDescription = null,
                                tint = HoloCyan
                            )
                            Column {
                                Text(
                                    text = "Motion sensor lighting",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                                Text(
                                    text = if (tilt.sensorActive) "Gyroscope & gravity active" else "Ambient drift active",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkMuted
                                )
                            }
                        }
                        Switch(
                            checked = preferences.motionPhysicsEnabled,
                            onCheckedChange = onToggleMotionPhysics,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF041021),
                                checkedTrackColor = HoloCyan
                            ),
                            modifier = Modifier.testTag("motion_sensor_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = HoloViolet
                            )
                            Column {
                                Text(
                                    text = "Tactile ripple haptics",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Subtle pulse when tapping the sphere",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkMuted
                                )
                            }
                        }
                        Switch(
                            checked = preferences.hapticsEnabled,
                            onCheckedChange = onToggleHaptics,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF041021),
                                checkedTrackColor = HoloViolet
                            )
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LightMode,
                                    contentDescription = null,
                                    tint = HoloIce,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Specular glow intensity",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                            }
                            Text(
                                text = "${(lightingDraft * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = HoloCyan
                            )
                        }
                        Slider(
                            value = lightingDraft,
                            onValueChange = { lightingDraft = it },
                            onValueChangeFinished = { onChangeLightingIntensity(lightingDraft) },
                            valueRange = 0.25f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = HoloIce,
                                activeTrackColor = HoloCyan,
                                inactiveTrackColor = Color(0x28FFFFFF)
                            )
                        )
                    }
                }
            }
        }

        // Custom System Instruction
        item {
            LiquidGlassSurface(
                tilt = tilt,
                lightingIntensity = lightingDraft,
                shape = RoundedCornerShape(26.dp),
                contentPadding = 18.dp,
                interactiveRipple = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "CUSTOM SYSTEM INSTRUCTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloCyan
                    )
                    OutlinedTextField(
                        value = customDraft,
                        onValueChange = { customDraft = it.take(2000) },
                        placeholder = {
                            Text("e.g., Always explain trade-offs concisely and use Kotlin examples.")
                        },
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HoloCyan,
                            unfocusedBorderColor = GlassStrokeSubtle,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveCustomInstruction(customDraft) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HoloCyan,
                            contentColor = Color(0xFF041021)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Instructions")
                    }
                }
            }
        }

        // Account & Sign Out
        item {
            LiquidGlassSurface(
                tilt = tilt,
                lightingIntensity = lightingDraft * 0.8f,
                shape = RoundedCornerShape(26.dp),
                contentPadding = 18.dp,
                interactiveRipple = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!userPhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = userPhotoUrl,
                                contentDescription = stringResource(id = R.string.cd_user_avatar),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, GlassStrokeCyan, CircleShape)
                            )
                        } else {
                            HolographicOrbBadge(size = 44.dp)
                        }
                        Column {
                            Text(
                                text = preferences.displayName.ifBlank { "Signed in with Google" },
                                style = MaterialTheme.typography.titleSmall,
                                color = HoloIce
                            )
                            Text(
                                text = userEmail.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                        }
                    }

                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ErrorCrimson.copy(alpha = 0.22f),
                            contentColor = ErrorCrimson
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Exit")
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) HoloCyan.copy(alpha = 0.24f) else Color.Transparent)
            .border(
                1.dp,
                if (selected) GlassStrokeCyan else Color.Transparent,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
    ) {
        Icon(
            imageVector = if (label.contains("WebGL")) Icons.Rounded.Code else Icons.Rounded.ViewInAr,
            contentDescription = null,
            tint = if (selected) HoloCyan else InkMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) HoloIce else InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TelemetryChip(label: String, value: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x16FFFFFF))
            .border(1.dp, GlassStrokeSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = HoloCyan
        )
    }
}
