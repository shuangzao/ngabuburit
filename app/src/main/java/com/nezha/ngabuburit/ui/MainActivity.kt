package com.nezha.ngabuburit.ui
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.SessionStore
import com.nezha.ngabuburit.databinding.ActivityMainBinding
import com.nezha.ngabuburit.ui.auth.AuthFragment
import com.nezha.ngabuburit.ui.create.CreateFragment
import com.nezha.ngabuburit.ui.home.HomeFragment
import com.nezha.ngabuburit.ui.profile.ProfileFragment
import com.nezha.ngabuburit.ui.room.RoomFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
@AndroidEntryPoint class MainActivity : AppCompatActivity() {
    @Inject lateinit var session: SessionStore
    private lateinit var binding: ActivityMainBinding
    private var currentTab = 0
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.navHome.setOnClickListener { selectTab(0) }
        binding.navCreate.setOnClickListener { selectTab(1) }
        binding.navProfile.setOnClickListener { selectTab(2) }
        lifecycleScope.launch {
            val token = session.token.first()
            session.cachedToken = token
            if (token.isNullOrBlank()) showAuth() else selectTab(0, force = true)
        }
    }
    private fun showAuth() {
        binding.navPill.isVisible = false
        replace(AuthFragment(), animate = true)
    }
    fun onLoggedIn() { binding.navPill.isVisible = true; selectTab(0, force = true) }
    fun onLoggedOut() = showAuth()
    fun openRoom(roomId: Long) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.slide_in_right, R.anim.fade_out,
                R.anim.fade_in, R.anim.slide_out_right)
            .replace(R.id.container, RoomFragment.newInstance(roomId))
            .addToBackStack("room").commit()
    }
    private fun selectTab(tab: Int, force: Boolean = false) {
        if (tab == currentTab && !force) return
        currentTab = tab
        val tabs = listOf(binding.navHome, binding.navCreate, binding.navProfile)
        tabs.forEachIndexed { index, view ->
            view.setTextColor(Color.parseColor(if (index == tab) "#F5F5F5" else "#A8A8A8"))
            view.typeface = if (index == tab)
                android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }
        movePill(tabs[tab])
        Anim.press(tabs[tab])
        replace(when (tab) {
            1 -> CreateFragment()
            2 -> ProfileFragment()
            else -> HomeFragment()
        }, animate = true)
    }
    private fun movePill(target: View) {
        target.post {
            val center = target.x + target.width / 2f
            binding.navPill.animate()
                .x(center - binding.navPill.width / 2f)
                .setDuration(320)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()
        }
    }
    private fun replace(fragment: Fragment, animate: Boolean) {
        val tx = supportFragmentManager.beginTransaction()
        if (animate) tx.setCustomAnimations(R.anim.fade_slide_in, R.anim.fade_out)
        tx.replace(R.id.container, fragment).commit()
    }
}
