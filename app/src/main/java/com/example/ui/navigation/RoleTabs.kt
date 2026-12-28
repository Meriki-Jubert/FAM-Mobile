package com.example.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.data.network.UserRole

data class RoleTab(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isComingSoon: Boolean = true,
)

object FamsRoutes {
    const val OVERVIEW = "overview"
    const val RESULTS = "results"
    const val GPA = "gpa"
    const val STUDY = "study"
    const val USERS = "users"
    const val AUDIT = "audit"
    const val HISTORY = "history"
    const val ACCOUNT = "account"
}

object RoleTabs {
    fun forRole(role: UserRole?): List<RoleTab> = when (role) {
        UserRole.ADMIN -> listOf(
            RoleTab(FamsRoutes.OVERVIEW, R.string.tab_overview, Icons.Filled.Home, Icons.Outlined.Home, isComingSoon = false),
            RoleTab(FamsRoutes.STUDY, R.string.tab_study, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, isComingSoon = false),
            RoleTab(FamsRoutes.USERS, R.string.tab_users, Icons.Filled.Groups, Icons.Outlined.Groups, isComingSoon = true),
            RoleTab(FamsRoutes.AUDIT, R.string.tab_audit, Icons.Filled.Policy, Icons.Outlined.Policy, isComingSoon = true),
            RoleTab(FamsRoutes.ACCOUNT, R.string.tab_account, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, isComingSoon = false),
        )

        UserRole.PARENT -> listOf(
            RoleTab(FamsRoutes.OVERVIEW, R.string.tab_overview, Icons.Filled.Home, Icons.Outlined.Home, isComingSoon = false),
            RoleTab(FamsRoutes.RESULTS, R.string.tab_results, Icons.Filled.Description, Icons.Outlined.Description, isComingSoon = false),
            RoleTab(FamsRoutes.STUDY, R.string.tab_study, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, isComingSoon = false),
            RoleTab(FamsRoutes.HISTORY, R.string.tab_history, Icons.Filled.History, Icons.Outlined.History, isComingSoon = true),
            RoleTab(FamsRoutes.ACCOUNT, R.string.tab_account, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, isComingSoon = false),
        )

        UserRole.STUDENT, null -> listOf(
            RoleTab(FamsRoutes.OVERVIEW, R.string.tab_overview, Icons.Filled.Home, Icons.Outlined.Home, isComingSoon = false),
            RoleTab(FamsRoutes.RESULTS, R.string.tab_results, Icons.Filled.Description, Icons.Outlined.Description, isComingSoon = false),
            RoleTab(FamsRoutes.GPA, R.string.tab_gpa, Icons.Filled.TrackChanges, Icons.Outlined.TrackChanges, isComingSoon = false),
            RoleTab(FamsRoutes.STUDY, R.string.tab_study, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, isComingSoon = false),
            RoleTab(FamsRoutes.ACCOUNT, R.string.tab_account, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, isComingSoon = false),
        )
    }
}
