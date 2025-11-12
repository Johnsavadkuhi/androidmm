// MainActivity.kt
package com.example.myapplication

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.*

data class Contact(val name: String, val phone: String, val standardizedPhone: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ContactListScreen(contentResolver)
                }
            }
        }
    }
}

@Composable
fun ContactListScreen(contentResolver: ContentResolver) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf(listOf<Contact>()) }
    var permissionGranted by remember { mutableStateOf(false) }

    val requestPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            permissionGranted = isGranted
            if (isGranted) {
                contacts = loadContacts(contentResolver, context)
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
            contacts = loadContacts(contentResolver, context)
        }
    }

    if (!permissionGranted) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "Permission required to read contacts")
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            // Display contact count at the top
            Text(
                text = "Total contacts: ${contacts.size}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(16.dp)
            )

            // Display country code info
            val countryCode = getCountryCode(context)
            Text(
                text = "Country: $countryCode",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp)
            ) {
                items(contacts) { contact ->
                    ContactItem(contact)
                }
            }
        }
    }
}

@Composable
fun ContactItem(contact: Contact) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Contact Name
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Original Phone Number
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Original: ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = contact.phone,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // E.164 Standardized Phone Number (highlighted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "E.164: ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = contact.standardizedPhone,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Show E.164 validation status
            val isValidE164 = isValidE164Format(contact.standardizedPhone)
            Text(
                text = if (isValidE164) "✓ Valid E.164 format" else "⚠ Not valid E.164",
                style = MaterialTheme.typography.labelSmall,
                color = if (isValidE164) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

fun loadContacts(contentResolver: ContentResolver, context: Context): List<Contact> {
    val contactsMap = linkedMapOf<String, Contact>() // standardizedPhone -> Contact
    val countryCode = getCountryCode(context)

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
            val name = it.getString(nameIndex)?.trim() ?: "Unknown"
            val phone = it.getString(phoneIndex)?.trim() ?: continue

            // Standardize the phone number to E.164 format
            val standardizedPhone = formatToE164(phone, countryCode)

            // Skip if standardization failed or number is too short
            if (standardizedPhone.length < 8) continue

            // Add only if this standardized number hasn't been added before
            if (!contactsMap.containsKey(standardizedPhone)) {
                contactsMap[standardizedPhone] = Contact(name, phone, standardizedPhone)
            }
        }
    }

    // Convert to list and sort by name
    return contactsMap.values.toList().sortedBy { it.name.lowercase() }
}

fun getCountryCode(context: Context): String {
    return try {
        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val countryCode = telephonyManager.networkCountryIso
        if (countryCode.isNullOrEmpty()) {
            // Fallback to device locale
            Locale.getDefault().country
        } else {
            countryCode.uppercase()
        }
    } catch (e: Exception) {
        // Fallback to device locale
        Locale.getDefault().country
    }
}

fun formatToE164(phone: String, countryCode: String): String {
    // Remove all non-digit characters except leading +
    var normalized = if (phone.startsWith("+")) {
        "+" + phone.substring(1).replace(Regex("[^0-9]"), "")
    } else {
        phone.replace(Regex("[^0-9]"), "")
    }

    // If number doesn't start with +, add country code
    if (!normalized.startsWith("+")) {
        val countryCallingCode = getCountryCallingCode(countryCode)
        if (countryCallingCode.isNotEmpty()) {
            normalized = "+$countryCallingCode$normalized"
        }
        // If we can't determine country code, return as local number (not E.164 compliant)
    }

    return normalized
}

fun isValidE164Format(phone: String): Boolean {
    // E.164 format: +[1-15 digits][subscriber number with max 15 digits]
    // Total max length: 1 (for +) + 15 (country code) + 15 (subscriber) = 16, but actually max is 15 digits after +
    val e164Regex = Regex("^\\+[1-9]\\d{1,14}\$")
    return e164Regex.matches(phone)
}

fun getCountryCallingCode(countryCode: String): String {
    // Comprehensive list of country calling codes according to E.164
    return when (countryCode.uppercase()) {
        // North America
        "US", "CA" -> "1"  // USA/Canada
        // Europe
        "GB", "GG", "IM", "JE" -> "44"  // UK & Crown Dependencies
        "DE" -> "49"  // Germany
        "FR" -> "33"  // France
        "IT" -> "39"  // Italy
        "ES" -> "34"  // Spain
        "NL" -> "31"  // Netherlands
        "BE" -> "32"  // Belgium
        "CH" -> "41"  // Switzerland
        "AT" -> "43"  // Austria
        "SE" -> "46"  // Sweden
        "NO" -> "47"  // Norway
        "DK" -> "45"  // Denmark
        "FI" -> "358" // Finland
        "PL" -> "48"  // Poland
        "CZ" -> "420" // Czech Republic
        "SK" -> "421" // Slovakia
        "HU" -> "36"  // Hungary
        "RO" -> "40"  // Romania
        "BG" -> "359" // Bulgaria
        "GR" -> "30"  // Greece
        "PT" -> "351" // Portugal
        "IE" -> "353" // Ireland
        "LU" -> "352" // Luxembourg
        "EE" -> "372" // Estonia
        "LV" -> "371" // Latvia
        "LT" -> "370" // Lithuania
        "MT" -> "356" // Malta
        "CY" -> "357" // Cyprus
        "IS" -> "354" // Iceland
        "AL" -> "355" // Albania
        "BA" -> "387" // Bosnia
        "HR" -> "385" // Croatia
        "MK" -> "389" // North Macedonia
        "ME" -> "382" // Montenegro
        "RS" -> "381" // Serbia
        "SI" -> "386" // Slovenia

        // Asia
        "IR" -> "98"  // Iran
        "IN" -> "91"  // India
        "CN" -> "86"  // China
        "JP" -> "81"  // Japan
        "KR" -> "82"  // South Korea
        "SG" -> "65"  // Singapore
        "MY" -> "60"  // Malaysia
        "TH" -> "66"  // Thailand
        "ID" -> "62"  // Indonesia
        "PH" -> "63"  // Philippines
        "VN" -> "84"  // Vietnam
        "TW" -> "886" // Taiwan
        "HK" -> "852" // Hong Kong
        "MO" -> "853" // Macau
        "BD" -> "880" // Bangladesh
        "PK" -> "92"  // Pakistan
        "LK" -> "94"  // Sri Lanka
        "NP" -> "977" // Nepal
        "MM" -> "95"  // Myanmar
        "KH" -> "855" // Cambodia
        "LA" -> "856" // Laos
        "MN" -> "976" // Mongolia
        "BT" -> "975" // Bhutan
        "MV" -> "960" // Maldives
        "BN" -> "673" // Brunei

        // Middle East
        "SA" -> "966" // Saudi Arabia
        "AE" -> "971" // UAE
        "QA" -> "974" // Qatar
        "KW" -> "965" // Kuwait
        "BH" -> "973" // Bahrain
        "OM" -> "968" // Oman
        "YE" -> "967" // Yemen
        "JO" -> "962" // Jordan
        "LB" -> "961" // Lebanon
        "SY" -> "963" // Syria
        "IQ" -> "964" // Iraq
        "PS" -> "970" // Palestine

        // Africa
        "ZA" -> "27"  // South Africa
        "NG" -> "234" // Nigeria
        "EG" -> "20"  // Egypt
        "KE" -> "254" // Kenya
        "ET" -> "251" // Ethiopia
        "GH" -> "233" // Ghana
        "TZ" -> "255" // Tanzania
        "UG" -> "256" // Uganda
        "DZ" -> "213" // Algeria
        "MA" -> "212" // Morocco
        "TN" -> "216" // Tunisia
        "LY" -> "218" // Libya
        "SD" -> "249" // Sudan
        "SN" -> "221" // Senegal
        "CI" -> "225" // Ivory Coast
        "CM" -> "237" // Cameroon
        "MG" -> "261" // Madagascar

        // South America
        "BR" -> "55"  // Brazil
        "AR" -> "54"  // Argentina
        "CO" -> "57"  // Colombia
        "PE" -> "51"  // Peru
        "VE" -> "58"  // Venezuela
        "CL" -> "56"  // Chile
        "EC" -> "593" // Ecuador
        "BO" -> "591" // Bolivia
        "PY" -> "595" // Paraguay
        "UY" -> "598" // Uruguay

        // Central America & Caribbean
        "MX" -> "52"  // Mexico
        "CR" -> "506" // Costa Rica
        "PA" -> "507" // Panama
        "DO" -> "1"   // Dominican Republic
        "CU" -> "53"  // Cuba
        "GT" -> "502" // Guatemala
        "SV" -> "503" // El Salvador
        "HN" -> "504" // Honduras
        "NI" -> "505" // Nicaragua
        "PR" -> "1"   // Puerto Rico
        "JM" -> "1"   // Jamaica
        "HT" -> "509" // Haiti

        // Oceania
        "AU" -> "61"  // Australia
        "NZ" -> "64"  // New Zealand
        "FJ" -> "679" // Fiji
        "PG" -> "675" // Papua New Guinea
        "SB" -> "677" // Solomon Islands
        "VU" -> "678" // Vanuatu
        "NC" -> "687" // New Caledonia
        "PF" -> "689" // French Polynesia

        else -> ""
    }
}