package com.greenstage.ui.events

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.greenstage.ui.components.SearchBar
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.greenstage.app.R
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSecondary
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.OutlineVariant
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.ParticipantInfo
import com.greenstage.ui.components.CategoryChip
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StudentHeader
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun EventDetailsScreen(
    eventId: String,
    viewModel: EventViewModel,
    onBack: () -> Unit,
    isAdmin: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(eventId) {
        viewModel.loadEvent(eventId)
    }

    var showTicketDialog by remember { mutableStateOf(false) }

    if (showTicketDialog) {
        val state = uiState as? EventUiState.Success
        if (state != null) {
            val event = state.event
            val currentUserId = remember { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: "" }
            val qrBitmap = remember(event.id) {
                QrCodeGenerator.generateQrCodeBitmap("greenstage://checkin?event=${event.id}&student=$currentUserId")
            }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showTicketDialog = false },
                confirmButton = {
                    Button(
                        onClick = { showTicketDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = Primary, contentColor = OnPrimary),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                },
                title = { Text("Digital Event Ticket", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = OnSurfaceCard)
                        Text("Venue: ${event.venue}", style = MaterialTheme.typography.bodyMedium, color = OnSurfaceVariant)

                        if (qrBitmap != null) {
                            androidx.compose.foundation.Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Ticket QR Code",
                                modifier = Modifier.size(200.dp)
                            )
                        }
                        Text("Show this QR code at the venue check-in desk.", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                    }
                },
                containerColor = SurfaceCard,
                shape = RoundedCornerShape(12.dp)
            )
        }
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Event Details", onBack = onBack) },
        bottomBar = {
            if (!isAdmin) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val state = uiState as? EventUiState.Success
                if (state != null) {
                    val now = System.currentTimeMillis()
                    val isPastDeadline = state.event.registrationDeadline?.let { now > it } ?: false
                    val isPastStart = now >= state.event.startAt
                    val isRegistrationClosed = isPastDeadline || isPastStart

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceCard)
                            .border(width = 2.dp, color = Outline)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.isRegistered) {
                            Button(
                                onClick = { showTicketDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(2.dp, Outline),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SoftYellow,
                                    contentColor = OnSurfaceCard
                                )
                            ) {
                                Text("View Digital Ticket & QR Code", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (state.isBookmarked) viewModel.removeBookmark(eventId, context)
                                    else viewModel.addBookmark(eventId, context)
                                },
                                enabled = !state.isActionLoading,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(2.dp, Outline),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.isBookmarked) SoftYellow else SurfaceCard,
                                    contentColor = OnSurfaceCard
                                )
                            ) {
                                Text(
                                    if (state.isBookmarked) "▮  Bookmarked" else "▯  Bookmark",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = {
                                    if (state.isRegistered) viewModel.cancelRegistration(eventId, context)
                                    else viewModel.registerForEvent(eventId, context)
                                },
                                enabled = !state.isActionLoading && (!isRegistrationClosed || state.isRegistered),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(6.dp),
                                border = androidx.compose.foundation.BorderStroke(2.dp, Outline),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = when {
                                        state.isRegistered -> Secondary
                                        isRegistrationClosed -> OutlineVariant
                                        else -> Primary
                                    },
                                    contentColor = when {
                                        state.isRegistered -> OnSecondary
                                        isRegistrationClosed -> OnSurfaceVariant
                                        else -> OnPrimary
                                    }
                                )
                            ) {
                                Text(
                                    when {
                                        state.isRegistered -> "Cancel Registration"
                                        isPastStart -> "Event Started"
                                        isPastDeadline -> "Registration Closed"
                                        else -> "Register"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        modifier = modifier
    ) { paddingValues ->
        when (val state = uiState) {
            is EventUiState.Loading -> LoadingIndicator(
                modifier = Modifier.padding(paddingValues)
            )
            is EventUiState.Error -> ErrorState(
                message = state.message,
                onRetry = { viewModel.loadEvent(eventId) },
                modifier = Modifier.padding(paddingValues)
            )
            is EventUiState.Success -> {
                val event = state.event
                val shape = RoundedCornerShape(8.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    OffsetShadowCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        if (event.imageUrl.isNullOrBlank()) {
                            Image(
                                painter = painterResource(R.drawable.green_stage_logo),
                                contentDescription = event.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(208.dp)
                                    .background(SurfaceCard)
                                    .padding(32.dp)
                            )
                        } else {
                            AsyncImage(
                                model = event.imageUrl,
                                contentDescription = event.title,
                                contentScale = ContentScale.Crop,
                                placeholder = painterResource(R.drawable.green_stage_logo),
                                error = painterResource(R.drawable.green_stage_logo),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(208.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryChip(category = event.category)
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OffsetShadowCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("⌖  Venue", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                Text(event.venue, style = MaterialTheme.typography.bodyLarge, color = OnSurfaceCard)
                            }
                            HorizontalDivider(thickness = 2.dp, color = OutlineVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                val locale = LocalConfiguration.current.locales[0]
                                val dateFormat = SimpleDateFormat("MMM d, yyyy", locale)
                                val timeFormat = SimpleDateFormat("h:mm a", locale)
                                ScheduleColumn(
                                    modifier = Modifier.weight(1f),
                                    label = "Starts",
                                    date = dateFormat.format(Date(event.startAt)),
                                    time = timeFormat.format(Date(event.startAt))
                                )
                                ScheduleColumn(
                                    modifier = Modifier.weight(1f),
                                    label = "Ends",
                                    date = dateFormat.format(Date(event.endAt)),
                                    time = timeFormat.format(Date(event.endAt))
                                )
                            }
                            event.registrationDeadline?.let { deadline ->
                                val locale = LocalConfiguration.current.locales[0]
                                val dateFormat = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", locale)
                                HorizontalDivider(thickness = 2.dp, color = OutlineVariant)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("⏳  Registration Deadline", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                    Text(
                                        text = dateFormat.format(Date(deadline)),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (System.currentTimeMillis() > deadline) MaterialTheme.colorScheme.error else OnSurfaceCard
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "About This Event",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = event.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Admin View: Participants / Attendees Section
                    if (isAdmin) {
                        var searchQuery by remember { mutableStateOf("") }
                        val filteredParticipants = remember(state.participants, searchQuery) {
                            if (searchQuery.isBlank()) {
                                state.participants
                            } else {
                                state.participants.filter {
                                    it.name.contains(searchQuery, ignoreCase = true) ||
                                    it.email.contains(searchQuery, ignoreCase = true)
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Event Participants",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = PowderBlue,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.border(2.dp, Outline, RoundedCornerShape(50))
                                ) {
                                    Text(
                                        text = "${state.participants.size} Registered",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnSurfaceCard,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (state.participants.isEmpty()) {
                                OffsetShadowCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(2.dp, Outline, shape),
                                    shape = shape,
                                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                                ) {
                                    Text(
                                        text = "No participants registered yet for this event.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = OnSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                SearchBar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = "Search by name or email...",
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (filteredParticipants.isEmpty()) {
                                    OffsetShadowCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(2.dp, Outline, shape),
                                        shape = shape,
                                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                                    ) {
                                        Text(
                                            text = "No participants found matching \"$searchQuery\".",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = OnSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    ParticipantsTable(participants = filteredParticipants)
                                }
                            }
                        }
                    }

                    state.actionError?.let { errorMsg ->
                        Text(
                            text = errorMsg,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParticipantsTable(
    participants: List<ParticipantInfo>,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val dateFormat = SimpleDateFormat("MMM d, yyyy • h:mm a", LocalConfiguration.current.locales[0])

    OffsetShadowCard(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, Outline, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Table Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Attendee",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = OnSurfaceVariant
                )
                Text(
                    text = "Registered",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = OnSurfaceVariant
                )
            }
            HorizontalDivider(thickness = 2.dp, color = OutlineVariant)

            // Table Rows
            participants.forEachIndexed { index, participant ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = participant.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = OnSurfaceCard
                        )
                        Text(
                            text = participant.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceVariant
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = dateFormat.format(Date(participant.registeredAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceVariant
                        )
                        Surface(
                            color = SoftYellow,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.border(1.dp, Outline, RoundedCornerShape(50))
                        ) {
                            Text(
                                text = "ATTENDEE",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = OnSurfaceCard,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (index < participants.size - 1) {
                    HorizontalDivider(thickness = 1.dp, color = OutlineVariant)
                }
            }
        }
    }
}

@Composable
private fun ScheduleColumn(
    label: String,
    date: String,
    time: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
        Text(date, style = MaterialTheme.typography.bodyMedium, color = OnSurfaceCard)
        Text(time, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
    }
}
