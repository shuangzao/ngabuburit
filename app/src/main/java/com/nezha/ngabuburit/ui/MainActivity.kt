package com.nezha.ngabuburit.ui
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.SessionStore
import com.nezha.ngabuburit.core.update.Updater
import com.nezha.ngabuburit.databinding.ActivityMainBinding
import com.nezha.ngabuburit.ui.auth.AuthFragment
import com.nezha.ngabuburit.ui.create.CreateFragment
import com.nezha.ngabuburit.ui.explore.ExploreFragment
import com.nezha.ngabuburit.ui.home.HomeFragment
import com.nezha.ngabuburit.ui.profile.ProfileFragment
import com.nezha.ngabuburit.ui.room.RoomFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject
@AndroidEntryPoint class MainActivity : AppCompatActivity() {
    @Inject lateinit var session: SessionStore
    @Inject lateinit var repo: Repository
    private lateinit var binding: ActivityMainBinding
    private var currentTab = -1
    private var authenticated = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.navHome.setOnClickListener { selectTab(0) }
        binding.navExplore.setOnClickListener { selectTab(1) }
        binding.navCreate.setOnClickListener { selectTab(2) }
        binding.navProfile.setOnClickListener { selectTab(3) }
        binding.gateRetry.setOnClickListener { checkAuth() }
        supportFragmentManager.addOnBackStackChangedListener {
            if (authenticated && supportFragmentManager.backStackEntryCount == 0) {
                binding.bottomNav.isVisible = true
            }
        }
        checkAuth()
    }
    override fun onResume() {
        super.onResume()
        // Popup update juga saat aplikasi dibuka kembali, bukan cuma login.
        Updater.check(this, lifecycleScope, supportFragmentManager)
    }
    /** Auth guard: nothing behind the gate renders until the token is
        validated against the backend. No token or 401 -> login. */
    private fun checkAuth() {
        authenticated = false
        binding.bottomNav.isVisible = false
        binding.gate.isVisible = true
        binding.gateLoading.isVisible = true
        binding.gateError.isVisible = false
        binding.gateRetry.isVisible = false
        lifecycleScope.launch {
            val token = session.token.first()
            session.cachedToken = token
            if (token.isNullOrBlank()) { showAuth(); return@launch }
            runCatching { repo.me() }
                .onSuccess { enterApp() }
                .onFailure { e ->
                    if (e is HttpException && e.code() == 401) {
                        session.clear(); showAuth()
                    } else {
                        binding.gateLoading.isVisible = false
                        binding.gateError.isVisible = true
                        binding.gateError.text = "Tidak bisa terhubung ke server. Periksa koneksi lalu coba lagi."
                        binding.gateRetry.isVisible = true
                    }
                }
        }
    }
    private fun enterApp() {
        authenticated = true
        binding.gate.isVisible = false
        binding.bottomNav.isVisible = true
        selectTab(0, force = true)
        Updater.check(this, lifecycleScope, supportFragmentManager)
    }
    private fun showAuth() {
        authenticated = false
        currentTab = -1
        binding.gate.isVisible = false
        binding.bottomNav.isVisible = false
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        replace(AuthFragment(), animate = true)
        Updater.check(this, lifecycleScope, supportFragmentManager)
    }
    fun onLoggedIn() = enterApp()
    fun selectExplore() = selectTab(1)
    fun onLoggedOut() = showAuth()
    fun openRoom(roomId: Long, sharedAvatar: View? = null, sharedTitle: View? = null) {
        if (!authenticated) { showAuth(); return }
        // Room fokus 1 page: bottom nav sembunyi selama di room.
        binding.bottomNav.isVisible = false
        val tx = supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.slide_in_right, R.anim.fade_out,
                R.anim.fade_in, R.anim.slide_out_right)
        if (sharedAvatar != null) {
            sharedAvatar.transitionName = "room-avatar-$roomId"
            tx.addSharedElement(sharedAvatar, sharedAvatar.transitionName)
        }
        if (sharedTitle != null) {
            sharedTitle.transitionName = "room-title-$roomId"
            tx.addSharedElement(sharedTitle, sharedTitle.transitionName)
        }
        tx.replace(R.id.container, RoomFragment.newInstance(roomId))
            .addToBackStack("room").commit()
    }
    private fun selectTab(tab: Int, force: Boolean = false) {
        if (!authenticated) { showAuth(); return }
        if (tab == currentTab && !force) return
        currentTab = tab
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        val tabs = listOf(binding.navHome, binding.navExplore, binding.navCreate, binding.navProfile)
        tabs.forEachIndexed { index, view ->
            view.setColorFilter(Color.parseColor(if (index == tab) "#000000" else "#999999"))
            view.alpha = if (index == tab) 1f else 0.7f
        }
        movePill(tabs[tab])
        Anim.press(tabs[tab])
        replace(when (tab) {
            1 -> ExploreFragment()
            2 -> CreateFragment()
            3 -> ProfileFragment()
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
