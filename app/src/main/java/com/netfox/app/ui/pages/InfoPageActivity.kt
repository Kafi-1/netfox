package com.netfox.app.ui.pages

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.netfox.app.databinding.ActivityInfoPageBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class InfoPageActivity : AppCompatActivity() {

    private lateinit var binding: ActivityInfoPageBinding

    companion object {
        const val EXTRA_PAGE_ID = "page_id"
        const val PAGE_PRIVACY = "privacy_policy"
        const val PAGE_SUPPORT = "support"
        const val PAGE_PAYMENT = "payment"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityInfoPageBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val pageId = intent.getStringExtra(EXTRA_PAGE_ID) ?: PAGE_PRIVACY

        binding.btnBack.setOnClickListener { finish() }
        binding.progressBar.visibility = View.VISIBLE

        loadFromFirebase(pageId)
    }

    private fun loadFromFirebase(pageId: String) {
        FirebaseFirestore.getInstance()
            .collection("app_pages")
            .document(pageId)
            .get()
            .addOnSuccessListener { doc ->
                binding.progressBar.visibility = View.GONE
                if (doc.exists()) {
                    val title = doc.getString("title")
                    val content = doc.getString("content")

                    // If Firebase doc has empty content, use defaults
                    if (title.isNullOrBlank() || content.isNullOrBlank()) {
                        showDefaultContent(pageId)
                        return@addOnSuccessListener
                    }

                    binding.tvPageTitle.text = title
                    binding.tvPageContent.text = content

                    // Show extra fields for support page
                    val email = doc.getString("email")
                    val phone = doc.getString("phone")
                    if (!email.isNullOrEmpty() || !phone.isNullOrEmpty()) {
                        val contactInfo = buildString {
                            if (!email.isNullOrEmpty()) append("\n\nEmail: $email")
                            if (!phone.isNullOrEmpty()) append("\nPhone: $phone")
                        }
                        binding.tvPageContent.append(contactInfo)
                    }

                    // Show extra fields for payment page
                    val upiId = doc.getString("upi_id")
                    val methods = doc.getString("methods")
                    if (!upiId.isNullOrEmpty()) {
                        binding.tvPageContent.append("\n\nUPI: $upiId")
                    }
                    if (!methods.isNullOrEmpty()) {
                        binding.tvPageContent.append("\n\nPayment Methods:\n$methods")
                    }
                } else {
                    showDefaultContent(pageId)
                }
            }
            .addOnFailureListener {
                binding.progressBar.visibility = View.GONE
                showDefaultContent(pageId)
            }
    }

    private fun showDefaultContent(pageId: String) {
        when (pageId) {
            PAGE_PRIVACY -> {
                binding.tvPageTitle.text = "Privacy Policy"
                binding.tvPageContent.text = DEFAULT_PRIVACY
            }
            PAGE_SUPPORT -> {
                binding.tvPageTitle.text = "Support"
                binding.tvPageContent.text = DEFAULT_SUPPORT
            }
            PAGE_PAYMENT -> {
                binding.tvPageTitle.text = "Payment & Plans"
                binding.tvPageContent.text = DEFAULT_PAYMENT
            }
        }
    }

    private val DEFAULT_PRIVACY = """
NetFox Privacy Policy

Last updated: 2025

1. Information We Collect
We collect your email address and device information when you create an account. We do not collect personal data from guest users.

2. How We Use Your Information
- To provide and maintain our service
- To manage your account
- To provide customer support
- To detect and prevent fraud

3. Data Storage
Your data is stored securely on Firebase servers. We do not sell or share your personal information with third parties.

4. Device Information
We collect device IDs to enforce device limits on your subscription plan.

5. Streaming Data
We do not store your viewing history on our servers. All viewing data remains local to your device.

6. Children's Privacy
Our service is not intended for children under 13. We do not knowingly collect information from children.

7. Changes to This Policy
We may update this policy from time to time. We will notify you of any changes by updating the "Last updated" date.

8. Contact Us
If you have questions about this privacy policy, please contact us through the Support page.
    """.trimIndent()

    private val DEFAULT_SUPPORT = """
NetFox Support

Need help? We're here for you.

Common Issues:

• App not loading content?
  - Check your internet connection
  - Pull down to refresh the home page
  - Clear app cache from Settings

• Video not playing?
  - Some content may be region-restricted
  - Try a different quality setting
  - Check if the stream source is available

• Login issues?
  - Make sure your email and PIN are correct
  - Device limit may be reached (max 2 devices)
  - Contact admin to reset your devices

• Want Premium access?
  - Go to Profile → Upgrade to Premium
  - Contact admin for payment details

Contact:
Email: support@netfox.app
Response time: Within 24 hours
    """.trimIndent()

    private val DEFAULT_PAYMENT = """
NetFox Plans & Payment

FREE PLAN (Guest):
• 50 movies/series available
• Max 720p quality
• Ad-supported playback
• No downloads
• No wishlist

PREMIUM PLAN:
• 27,000+ movies & series
• Up to 4K quality
• No advertisements
• Download for offline
• Wishlist feature
• Priority support

Payment Methods:
• UPI
• Bank Transfer
• Mobile Banking

To upgrade:
1. Go to Profile → Upgrade to Premium
2. Contact admin with your registered email
3. Complete payment
4. Your plan will be activated within 1 hour

Note: All payments are non-refundable. Plan is valid for 30 days from activation.
    """.trimIndent()
}
