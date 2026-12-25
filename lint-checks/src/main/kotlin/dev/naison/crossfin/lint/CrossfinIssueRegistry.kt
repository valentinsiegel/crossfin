package dev.naison.crossfin.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API

/** The project's own Android Lint checks. */
class CrossfinIssueRegistry : IssueRegistry() {
    override val issues =
        listOf(
            OldContentReadDetector.ISSUE,
            WhenElseDetector.ISSUE,
            ForbiddenCallDetector.ISSUE,
            CatchCancellationDetector.ISSUE,
        )
    override val api = CURRENT_API
    override val vendor = Vendor(vendorName = "cross-fin", identifier = "dev.naison.crossfin.lint")
}
