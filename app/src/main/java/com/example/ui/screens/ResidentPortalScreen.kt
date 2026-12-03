package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.localization.AppLanguage
import com.example.localization.AppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.BangladeshClock
import com.example.util.ExportManager
import com.example.viewmodel.BuildingViewModel
import com.example.viewmodel.UiState

@Composable
fun ResidentPortalScreen(
    viewModel: BuildingViewModel,
    strings: AppStrings,
    language: AppLanguage,
    userProfile: UserProfile?,
    onShowMessage: (String) -> Unit
) {
    val floorsState by viewModel.floorsState.collectAsState()
    val billsState by viewModel.billsState.collectAsState()
    val complaintsState by viewModel.complaintsState.collectAsState()
    val announcementsState by viewModel.announcementsState.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        strings.myApartment,
        strings.myBills,
        strings.complaints,
        strings.notices
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Privacy Enforcement Banner
        Surface(
            color = EmeraldMist,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.residentPrivacyNotice, style = MaterialTheme.typography.labelMedium, color = DeepTealBrand)
            }
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag("resident_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> ResidentHomeTab(
                strings = strings,
                language = language,
                userProfile = userProfile,
                floorsState = floorsState,
                billsState = billsState,
                onSaveProfile = { name, phone ->
                    viewModel.updateOwnProfile(name, phone, language.code, strings.successSaved)
                }
            )
            1 -> ResidentBillsTab(
                strings = strings,
                billsState = billsState,
                onShowMessage = onShowMessage
            )
            2 -> ResidentComplaintsTab(
                strings = strings,
                userProfile = userProfile,
                complaintsState = complaintsState,
                onSubmit = { comp ->
                    viewModel.submitComplaint(comp, strings.successSaved)
                },
                onShowMessage = onShowMessage
            )
            3 -> ResidentNoticesTab(
                strings = strings,
                language = language,
                announcementsState = announcementsState
            )
        }
    }
}

@Composable
private fun ResidentHomeTab(
    strings: AppStrings,
    language: AppLanguage,
    userProfile: UserProfile?,
    floorsState: UiState<List<BuildingFloor>>,
    billsState: UiState<List<MonthlyBill>>,
    onSaveProfile: (String, String) -> Unit
) {
    var displayName by remember(userProfile?.displayName) { mutableStateOf(userProfile?.displayName ?: "") }
    var phone by remember(userProfile?.phone) { mutableStateOf(userProfile?.phone ?: "") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BangladeshDigitalClockCard(strings = strings, language = language) }

        item {
            val myFloors = (floorsState as? UiState.Success)?.data ?: emptyList()
            val myBills = (billsState as? UiState.Success)?.data ?: emptyList()
            val dueTotal = myBills.sumOf { it.outstandingAmount }

            GlassCard {
                Text(text = strings.myApartment, style = MaterialTheme.typography.titleLarge, color = DeepTealBrand)
                Spacer(Modifier.height(8.dp))
                if (myFloors.isEmpty()) {
                    Text(
                        text = "${userProfile?.assignedApartmentId?.ifBlank { "Assigned Unit Pending Admin Link" } ?: ""} (${userProfile?.email ?: ""})",
                        style = MaterialTheme.typography.bodyLarge
                    )
                } else {
                    myFloors.forEach { fl ->
                        Text(
                            text = "${if (language == AppLanguage.BN) fl.floorLabelBn else fl.floorLabelEn} — ${fl.apartmentName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldPrimary
                        )
                        Text("DESCO: ${fl.elecMeterNo.ifBlank { "-" }} | Gas: ${fl.gasMeterNo.ifBlank { "-" }}", style = MaterialTheme.typography.bodyMedium)
                        Text("${strings.serviceCharge}: ${BangladeshClock.formatCurrency(fl.serviceCharge)}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = if (dueTotal > 0) RoseSoft else EmeraldSoft,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "${strings.outstandingBills}: ${BangladeshClock.formatCurrency(dueTotal)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (dueTotal > 0) RoseDanger else EmeraldPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        item {
            GlassCard {
                Text(text = strings.updateProfile, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { if (displayName.isNotBlank()) onSaveProfile(displayName, phone) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_resident_profile_btn")
                ) {
                    Text(strings.save)
                }
            }
        }
    }
}

@Composable
private fun ResidentBillsTab(
    strings: AppStrings,
    billsState: UiState<List<MonthlyBill>>,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    when (billsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(billsState.message, color = RoseDanger)
        }
        is UiState.Success -> {
            if (billsState.data.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(strings.noRecordsFound, style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(billsState.data, key = { it.id }) { bill ->
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${bill.monthKey} • ${bill.apartmentNo}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Rent: ${BangladeshClock.formatCurrency(bill.rentAmount)} | Service: ${BangladeshClock.formatCurrency(bill.serviceCharge)}", style = MaterialTheme.typography.bodyMedium)
                                }
                                val statusColor = when (PaymentStatus.fromRaw(bill.paymentStatus)) {
                                    PaymentStatus.PAID -> EmeraldPrimary
                                    PaymentStatus.PARTIAL -> AmberWarning
                                    PaymentStatus.UNPAID -> RoseDanger
                                }
                                AssistChip(
                                    onClick = {},
                                    label = { Text(bill.paymentStatus, color = statusColor) }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Gas: ${BangladeshClock.formatCurrency(bill.gasBill)} (${bill.gasConsumption}) | DESCO: ${BangladeshClock.formatCurrency(bill.elecBill)} (${bill.elecConsumption} kWh)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Total: ${BangladeshClock.formatCurrency(bill.totalBill)} | Paid: ${BangladeshClock.formatCurrency(bill.paidAmount)} | Due: ${BangladeshClock.formatCurrency(bill.outstandingAmount)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepTealBrand
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        ExportManager.exportTextReportToPdf(
                                            context = context,
                                            fileName = "receipt_${bill.monthKey}_${bill.floorId}",
                                            title = "Payment Receipt / Bill — ${bill.apartmentNo}",
                                            subtitle = "Month: ${bill.monthKey}",
                                            lines = ExportManager.buildBillLines(bill)
                                        ).onSuccess { file ->
                                            ExportManager.shareFile(context, file, "application/pdf", strings.exportPdf)
                                        }.onFailure { onShowMessage(it.localizedMessage ?: "PDF failed") }
                                    }
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.exportPdf)
                                }
                                OutlinedButton(
                                    onClick = {
                                        ExportManager.exportTextReportToPdf(
                                            context = context,
                                            fileName = "print_${bill.monthKey}_${bill.floorId}",
                                            title = "Payment Receipt — ${bill.apartmentNo}",
                                            subtitle = "Month: ${bill.monthKey}",
                                            lines = ExportManager.buildBillLines(bill)
                                        ).onSuccess { file ->
                                            ExportManager.printPdfFile(context, file, "Bill_${bill.monthKey}")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.printDoc)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResidentComplaintsTab(
    strings: AppStrings,
    userProfile: UserProfile?,
    complaintsState: UiState<List<ComplaintRecord>>,
    onSubmit: (ComplaintRecord) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var isSuggestion by remember { mutableStateOf(false) }
    var name by remember(userProfile?.displayName) { mutableStateOf(userProfile?.displayName ?: "") }
    var floorApt by remember(userProfile?.assignedApartmentId) { mutableStateOf(userProfile?.assignedApartmentId?.ifBlank { "1st Floor / Unit 1A" } ?: "1st Floor / Unit 1A") }
    var mobile by remember(userProfile?.phone) { mutableStateOf(userProfile?.phone ?: "") }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Lift") }
    var description by remember { mutableStateOf("") }
    var pickedMediaUris by remember { mutableStateOf<List<String>>(emptyList()) }

    val categories = listOf(
        "Lift", "Electricity", "Gas", "Water", "Cleaning",
        "Security", "Staff Behaviour", "Noise", "Maintenance", "Other Issues"
    )
    var categoryExpanded by remember { mutableStateOf(false) }

    // Zero-Permission Android Photo Picker supporting photos & videos (max 5 attachments, <= 15MB each)
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris: List<Uri> ->
        val valid = mutableListOf<String>()
        for (uri in uris) {
            val mime = context.contentResolver.getType(uri) ?: ""
            val isAllowedType = mime.startsWith("image/") || mime.startsWith("video/")
            var sizeBytes = 0L
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (c.moveToFirst() && idx >= 0) sizeBytes = c.getLong(idx)
            }
            if (!isAllowedType) {
                onShowMessage("Unsupported file type: $mime")
            } else if (sizeBytes > 15L * 1024L * 1024L) {
                onShowMessage("File exceeds 15 MB limit")
            } else {
                valid.add(uri.toString())
            }
        }
        pickedMediaUris = valid.take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isSuggestion,
                        onClick = { isSuggestion = false },
                        label = { Text(strings.complaintTab) }
                    )
                    FilterChip(
                        selected = isSuggestion,
                        onClick = { isSuggestion = true },
                        label = { Text(strings.suggestionTab) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = floorApt, onValueChange = { floorApt = it }, label = { Text("Floor / Apartment") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))

                Box {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = {
                            IconButton(onClick = { categoryExpanded = true }) {
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Category")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        mediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Attach Photo / Video (${pickedMediaUris.size}/5)")
                }
                if (pickedMediaUris.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pickedMediaUris.forEach { uriStr ->
                            AsyncImage(
                                model = uriStr,
                                contentDescription = "Attachment",
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (name.isBlank() || title.isBlank() || description.isBlank() || mobile.isBlank()) {
                            onShowMessage(strings.requiredFieldError)
                        } else {
                            onSubmit(
                                ComplaintRecord(
                                    recordType = if (isSuggestion) ComplaintType.SUGGESTION.name else ComplaintType.COMPLAINT.name,
                                    residentName = name,
                                    floorId = userProfile?.assignedFloorId?.ifBlank { "floor_1" } ?: "floor_1",
                                    apartmentNo = floorApt,
                                    mobile = mobile,
                                    title = title,
                                    category = category,
                                    description = description,
                                    attachmentUris = pickedMediaUris,
                                    submissionDate = BangladeshClock.now().isoDate
                                )
                            )
                            title = ""
                            description = ""
                            pickedMediaUris = emptyList()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("submit_complaint_btn")
                ) {
                    Text(if (isSuggestion) strings.submitSuggestion else strings.submitComplaint)
                }
            }
        }

        item {
            Text(strings.myComplaints, style = MaterialTheme.typography.titleLarge)
        }

        val list = (complaintsState as? UiState.Success)?.data ?: emptyList()
        if (list.isEmpty()) {
            item { Text(strings.noRecordsFound, style = MaterialTheme.typography.bodyMedium) }
        } else {
            items(list, key = { it.id }) { item ->
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${item.title} (${item.category})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        AssistChip(onClick = {}, label = { Text(item.status) })
                    }
                    Text(item.description, style = MaterialTheme.typography.bodyMedium)
                    Text("${item.submissionDate} • ${item.recordType}", style = MaterialTheme.typography.labelMedium, color = MutedText)
                    if (item.adminResponse.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(color = SkyBlueSoft, shape = MaterialTheme.shapes.small) {
                            Text(
                                text = "Admin Response: ${item.adminResponse}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DeepTealBrand,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResidentNoticesTab(
    strings: AppStrings,
    language: AppLanguage,
    announcementsState: UiState<List<AnnouncementItem>>
) {
    val list = (announcementsState as? UiState.Success)?.data ?: emptyList()
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(strings.noRecordsFound)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(list, key = { it.id }) { notice ->
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = if (language == AppLanguage.BN) notice.titleBn else notice.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepTealBrand,
                            modifier = Modifier.weight(1f)
                        )
                        AssistChip(onClick = {}, label = { Text(notice.audience) })
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(if (language == AppLanguage.BN) notice.bodyBn else notice.body, style = MaterialTheme.typography.bodyMedium)
                    if (notice.eventDate.isNotBlank()) {
                        Text("Date: ${notice.eventDate}", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
                    }
                }
            }
        }
    }
}
