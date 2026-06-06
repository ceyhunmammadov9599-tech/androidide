package com.androidide.presentation.templates

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.androidide.presentation.theme.IDEColors

@Composable
fun NewProjectDialog(
    onDismiss       : () -> Unit,
    onCreateProject : (template: ProjectTemplate, projectName: String, packageName: String) -> Unit
) {
    var selected    by remember { mutableStateOf(ProjectTemplates.all.first()) }
    var projectName by remember { mutableStateOf("MyApp") }
    var packageName by remember { mutableStateOf("com.example.myapp") }
    var step        by remember { mutableIntStateOf(0) } // 0=template, 1=details

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(IDEColors.Surface)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IDEColors.ActivityBar)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    if (step == 0) "New Project" else "Configure",
                    color = IDEColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, "Close",
                        tint = IDEColors.TextMuted, modifier = Modifier.size(16.dp))
                }
            }

            if (step == 0) {
                // Template selection
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ProjectTemplates.all) { template ->
                        val isSelected = template.id == selected.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) IDEColors.Primary.copy(alpha = 0.1f)
                                    else IDEColors.SurfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) IDEColors.Primary else IDEColors.Border,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selected = template }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(template.icon, fontSize = 28.sp, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(template.name,
                                    color = if (isSelected) IDEColors.Primary else IDEColors.TextPrimary,
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(template.description,
                                    color = IDEColors.TextMuted, fontSize = 11.sp)
                                Text(template.language,
                                    color = IDEColors.Cyan, fontSize = 10.sp)
                            }
                            if (isSelected) {
                                Icon(Icons.Default.CheckCircle, null,
                                    tint = IDEColors.Primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { step = 1 },
                        colors  = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary)
                    ) {
                        Text("Next")
                        Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
                // Details form
                Column(modifier = Modifier.padding(16.dp)) {
                    // Template badge
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(IDEColors.SurfaceVariant)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(selected.icon, fontSize = 20.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(selected.name,
                            color = IDEColors.TextSecondary, fontSize = 13.sp)
                    }

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value         = projectName,
                        onValueChange = {
                            projectName = it
                            packageName = "com.example.${it.lowercase().replace(" ", "").replace("-", "")}"
                        },
                        label         = { Text("Project Name", color = IDEColors.TextMuted) },
                        modifier      = Modifier.fillMaxWidth(),
                        colors        = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor   = IDEColors.Primary,
                            unfocusedBorderColor = IDEColors.Border,
                            focusedTextColor     = IDEColors.TextPrimary,
                            unfocusedTextColor   = IDEColors.TextPrimary,
                            cursorColor          = IDEColors.Primary
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value         = packageName,
                        onValueChange = { packageName = it },
                        label         = { Text("Package Name", color = IDEColors.TextMuted) },
                        modifier      = Modifier.fillMaxWidth(),
                        colors        = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor   = IDEColors.Primary,
                            unfocusedBorderColor = IDEColors.Border,
                            focusedTextColor     = IDEColors.TextPrimary,
                            unfocusedTextColor   = IDEColors.TextPrimary,
                            cursorColor          = IDEColors.Primary
                        ),
                        singleLine = true
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { step = 0 },
                        modifier = Modifier.weight(1f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, IDEColors.Border)
                    ) {
                        Icon(Icons.Default.ChevronLeft, null, modifier = Modifier.size(16.dp),
                            tint = IDEColors.TextSecondary)
                        Text("Back", color = IDEColors.TextSecondary)
                    }
                    Button(
                        onClick = {
                            onCreateProject(selected, projectName, packageName)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        colors   = ButtonDefaults.buttonColors(containerColor = IDEColors.Primary),
                        enabled  = projectName.isNotBlank() && packageName.isNotBlank()
                    ) {
                        Icon(Icons.Default.Rocket, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create")
                    }
                }
            }
        }
    }
}
