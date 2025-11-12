// MainActivity.kt
package com.example.myapplication

import android.Manifest
import android.content.ContentResolver
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST

// Data classes
data class Contact(
    val name: String = "Unknown",
    val phone: String = ""
)

data class UploadRequest(
    val contacts: List<Contact>,
    val countryCode: String,
    val phoneNumber: String
)

data class UserData(
    val countryCode: String,
    val phoneNumber: String
)

// Country code data
data class CountryCode(
    val code: String,
    val name: String,
    val flag: String
)

// Sample country codes
val countryCodes = listOf(
    CountryCode("+1", "United States", "🇺🇸"),
    CountryCode("+44", "United Kingdom", "🇬🇧"),
    CountryCode("+91", "India", "🇮🇳"),
    CountryCode("+86", "China", "🇨🇳"),
    CountryCode("+81", "Japan", "🇯🇵"),
    CountryCode("+49", "Germany", "🇩🇪"),
    CountryCode("+33", "France", "🇫🇷"),
    CountryCode("+39", "Italy", "🇮🇹"),
    CountryCode("+34", "Spain", "🇪🇸"),
    CountryCode("+7", "Russia", "🇷🇺"),
    CountryCode("+55", "Brazil", "🇧🇷"),
    CountryCode("+52", "Mexico", "🇲🇽"),
    CountryCode("+61", "Australia", "🇦🇺"),
    CountryCode("+64", "New Zealand", "🇳🇿"),
    CountryCode("+82", "South Korea", "🇰🇷"),
    CountryCode("+65", "Singapore", "🇸🇬"),
    CountryCode("+60", "Malaysia", "🇲🇾"),
    CountryCode("+66", "Thailand", "🇹🇭"),
    CountryCode("+84", "Vietnam", "🇻🇳"),
    CountryCode("+62", "Indonesia", "🇮🇩"),
    CountryCode("+63", "Philippines", "🇵🇭"),
    CountryCode("+98", "Iran", "🇮🇷"),
    CountryCode("+971", "UAE", "🇦🇪"),
    CountryCode("+966", "Saudi Arabia", "🇸🇦"),
    CountryCode("+20", "Egypt", "🇪🇬"),
    CountryCode("+27", "South Africa", "🇿🇦"),
    CountryCode("+234", "Nigeria", "🇳🇬"),
    CountryCode("+254", "Kenya", "🇰🇪")
)
// Retrofit API
interface ApiService {
    @POST("contacts/upload")
    suspend fun uploadContacts(@Body request: UploadRequest)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(contentResolver)
                }
            }
        }
    }
}

@Composable
fun AppNavigation(contentResolver: ContentResolver) {
    var userData by remember { mutableStateOf<UserData?>(null) }

    if (userData == null) {
        LoginScreen { countryCode, phoneNumber ->
            userData = UserData(countryCode, phoneNumber)
        }
    } else {
        UploadContactsScreen(
            contentResolver = contentResolver,
            userData = userData!!,
            onLogout = { userData = null }
        )
    }
}

@Composable
fun LoginScreen(onLogin: (String, String) -> Unit) {
    var countryCode by remember { mutableStateOf("+1") }
    var phoneNumber by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Login",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        // Country Code Dropdown - FIXED VERSION
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Country Code",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // This Box will contain both the button and the dropdown menu
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { expanded = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors()
                ) {
                    val selectedCountry = countryCodes.find { it.code == countryCode }
                    Text(
                        text = selectedCountry?.let { "${it.flag} ${it.name} (${it.code})" } ?: "Select Country",
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Dropdown")
                }

                // DropdownMenu should be a sibling of the button, not a child
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.fillMaxWidth(0.9f) // Slightly less than full width for better appearance
                ) {
                    countryCodes.forEach { country ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${country.flag} ${country.name} (${country.code})",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            onClick = {
                                countryCode = country.code
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Phone Number Input
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Phone Number",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = {
                    if (it.all { char -> char.isDigit() }) {
                        phoneNumber = it
                        errorMessage = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Enter your phone number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true
            )
        }

        // Error message
        if (errorMessage.isNotEmpty()) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Login Button
        Button(
            onClick = {
                if (phoneNumber.trim().isEmpty()) {
                    errorMessage = "Please enter your phone number"
                } else if (phoneNumber.trim().length < 7) {
                    errorMessage = "Please enter a valid phone number"
                } else {
                    onLogin(countryCode, phoneNumber.trim())
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            enabled = phoneNumber.trim().isNotEmpty()
        ) {
            Text("Login")
        }

        // Info text
        Text(
            text = "You'll need to login before uploading contacts",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}


@Composable

fun UploadContactsScreen(
    contentResolver: ContentResolver,
    userData: UserData,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
    var permissionGranted by remember { mutableStateOf(false) }
    var uploadStatus by remember { mutableStateOf("") }

    val requestPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            permissionGranted = isGranted
            if (isGranted) {
                contacts = loadContacts(contentResolver)
            }
        }

    LaunchedEffect(Unit) {
        permissionGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (!permissionGranted) {
            requestPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        } else {
            contacts = loadContacts(contentResolver)
        }
    }

    Scaffold() { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            if (!permissionGranted) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Permission required to read contacts",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    Button(onClick = {
                        requestPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }) {
                        Text("Grant Permission")
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    // User info card
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Logged in as",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${userData.countryCode} ${userData.phoneNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "Total contacts: ${contacts.size}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp)
                    )

                    Button(
                        onClick = {
                            if (contacts.isEmpty()) {
                                uploadStatus = "No contacts to upload"
                                return@Button
                            }

                            uploadStatus = "Uploading..."
                            CoroutineScope(Dispatchers.IO).launch {
                                try {
                                    val retrofit = Retrofit.Builder()
                                        .baseUrl("http://172.20.10.12:3000/api/")
                                        .addConverterFactory(GsonConverterFactory.create())
                                        .build()

                                    val api = retrofit.create(ApiService::class.java)

                                    // Ensure non-null fields
                                    val safeContacts = contacts.map {
                                        Contact(
                                            name = it.name.ifEmpty { "Unknown" },
                                            phone = it.phone.ifEmpty { "" }
                                        )
                                    }

                                    // Create upload request with country code and phone number
                                    val uploadRequest = UploadRequest(
                                        contacts = safeContacts,
                                        countryCode = userData.countryCode,
                                        phoneNumber = userData.phoneNumber
                                    )

                                    api.uploadContacts(uploadRequest)
                                    uploadStatus = "Upload successful! Sent ${contacts.size} contacts"
                                } catch (e: Exception) {
                                    uploadStatus = "Upload failed: ${e.message}"
                                }
                            }
                        },
                        modifier = Modifier.padding(16.dp),
                        enabled = contacts.isNotEmpty()
                    ) {
                        Text("Upload Contacts")
                    }

                    Text(
                        text = uploadStatus,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )

                    // Show empty state
                    if (contacts.isEmpty()) {
                        Text(
                            text = "No contacts found or permission denied",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}

// Load contacts without standardization and without null
fun loadContacts(contentResolver: ContentResolver): List<Contact> {
    val contactsList = mutableListOf<Contact>()

    val cursor = contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        null,
        null,
        null,
        null
    )

    cursor?.use {
        val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val phoneIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

        while (it.moveToNext()) {
            val name = it.getString(nameIndex)?.trim().takeIf { !it.isNullOrEmpty() } ?: "Unknown"
            val phone = it.getString(phoneIndex)?.trim().takeIf { !it.isNullOrEmpty() } ?: ""
            contactsList.add(Contact(name, phone))
        }
    }

    return contactsList
}