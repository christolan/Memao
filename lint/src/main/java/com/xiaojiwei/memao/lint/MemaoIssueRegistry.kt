package com.xiaojiwei.memao.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue

class MemaoIssueRegistry : IssueRegistry() {
    override val issues: List<Issue> = listOf(RadiusLiteralDetector.ISSUE)
    override val api: Int = CURRENT_API
    override val minApi: Int = 14
    override val vendor: Vendor = Vendor(
        vendorName = "Memao",
        identifier = "com.xiaojiwei.memao:lint",
        feedbackUrl = "https://github.com/christolan/Memao/issues",
    )
}
