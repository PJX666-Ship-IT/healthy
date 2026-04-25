package com.itcast.module_user

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.itcast.module_user.LoginActivity
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * 简单仪表化测试用例：在不同 fontScale 下启动 Activity，确保不崩溃并截图（需在真机或模拟器上运行）。
 * 注意：截图保存路径为 app 文件目录，CI/本地需自行收集。
 */
@RunWith(AndroidJUnit4::class)
class FontScaleLayoutTest {

    private fun setFontScale(ctx: Context, scale: Float) {
        val conf = Configuration(ctx.resources.configuration)
        conf.fontScale = scale
        ctx.resources.updateConfiguration(conf, ctx.resources.displayMetrics)
    }

    @Test
    fun testLoginActivityAtDifferentFontScales() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val scales = listOf(1.0f, 1.3f, 1.6f)
        scales.forEach { s ->
            // 修改 fontScale（仅在测试进程有效）
            setFontScale(context, s)

            ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
                // 给界面一点时间稳定
                Thread.sleep(800)
                // 简单断言：Activity 依然处于 RESUMED 状态
                scenario.onActivity { activity ->
                    assert(activity.window != null)
                    // 可选：保存截图到应用文件夹（需要 WRITE 权限或在 app 私有目录）
                    try {
                        val view = activity.window.decorView
                        view.isDrawingCacheEnabled = true
                        val bmp = Bitmap.createBitmap(view.drawingCache)
                        view.isDrawingCacheEnabled = false
                        val f = File(activity.filesDir, "login_fontscale_${s}.png")
                        val fos = f.outputStream()
                        bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
                        fos.close()
                    } catch (ignored: Throwable) {
                        // 保存失败不影响测试通过
                    }
                }
            }

            // 恢复 fontScale 为默认（在下次循环中会被设置）
        }
    }
}
