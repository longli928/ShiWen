package app.errang.com.poems.gateway

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextWatcher
import android.text.method.LinkMovementMethod
import android.text.method.TransformationMethod
import android.text.style.ClickableSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.ShiWen.R
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/**
 * 账户与登录页（纯代码构建 UI，不新增任何资源；文本统一 App 字体霞鹜新致宋）。
 * 未登录：登录表单（邮箱+密码）/ 注册表单（邮箱、密码、确认密码、昵称）可切换；
 * 已登录：点头像选图 → 裁剪 → 上传图床 → 自动保存资料；昵称居中可改，保存更改。
 *
 * 由 LoginEntry.open 显式 Intent 启动（AndroidManifest 已注册）。
 */
@Suppress("DEPRECATION")
class LoginActivity : Activity(), View.OnClickListener {
    private var body: LinearLayout? = null
    private var waiting: LinearLayout? = null
    private var waitingLabel: TextView? = null
    private var emailView: EditText? = null
    private var passwordView: EditText? = null
    private var passwordAgainView: EditText? = null
    private var nameView: EditText? = null
    private var nicknameView: EditText? = null
    private var agreeBox: CheckBox? = null
    private var avatarPreview: ImageView? = null
    private var font: Typeface? = null

    /** 校验标红时保存输入框原背景，便于恢复。 */
    private val originalBackgrounds = HashMap<EditText, Drawable>()
    private var registerMode = false
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PoetryApi.auth = TokenStore.session(this)
        font = LoginEntry.appFont(this)
        setContentView(buildUi())
    }

    private fun buildUi(): View {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        // 夜间适配——页面底色复用 colorPrimary（values-night 自动深色），不再硬编码白。
        root.setBackgroundColor(LoginEntry.nightBackground(this))
        val statusBar = View(this)
        statusBar.setBackgroundColor(LoginEntry.nightBackground(this))
        statusBar.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, statusBarHeight()
        )
        root.addView(statusBar)
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setBackgroundColor(LoginEntry.nightBackground(this))
        header.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dim("x130", dp(52))
        )
        val back = backIcon()
        header.addView(
            back, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        val title = TextView(this)
        title.text = "账户与登录"
        title.typeface = font
        title.setTextColor(LoginEntry.nightTitle(this))
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x50", dp(17)).toFloat())
        header.addView(
            title, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(header)
        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        body = LinearLayout(this)
        body!!.orientation = LinearLayout.VERTICAL
        val pad = dim("x50", dp(18))
        body!!.setPadding(pad, pad, pad, pad)
        scroll.addView(
            body, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            scroll, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        render()
        return root
    }

    /** 返回图标：优先设置页同款 ic_arrow_back（API≥21 vector），低版本回退同字形 PNG。 */
    private fun backIcon(): View {
        val name = if (Build.VERSION.SDK_INT >= 21) "ic_arrow_back_black_24dp" else "ic_back_black_24dp"
        val icon = resources.getIdentifier(name, "drawable", packageName)
        if (icon != 0) {
            val view = ImageView(this)
            view.tag = "back"
            view.setOnClickListener(this)
            view.setImageResource(icon)
            view.setPadding(dim("x40", dp(14)), 0, dim("x40", dp(14)), 0)
            view.scaleType = ImageView.ScaleType.CENTER
            return view
        }
        val fallback = TextView(this)
        fallback.text = "←"
        fallback.tag = "back"
        fallback.setOnClickListener(this)
        fallback.typeface = font
        fallback.setTextColor(LoginEntry.nightTitle(this))
        fallback.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x50", dp(20)).toFloat())
        fallback.setPadding(dim("x40", dp(14)), 0, dim("x40", dp(14)), 0)
        return fallback
    }

    /** 按登录态/模式切换面板。 */
    private fun render() {
        body!!.removeAllViews()
        if (TokenStore.token(this).isNotEmpty()) renderAccount()
        else if (registerMode) renderRegister()
        else renderLogin()
        waiting = waitingRow()
        body!!.addView(waiting)
    }

    private fun renderAccount() {
        addHeading("已登录")
        avatarPreview = ImageView(this)
        avatarPreview!!.tag = "pick"
        avatarPreview!!.setOnClickListener(this)
        val side = maxOf(dp(72), dim("x220", dp(72)))
        val avatarLayout = LinearLayout.LayoutParams(side, side)
        avatarLayout.gravity = Gravity.CENTER_HORIZONTAL
        body!!.addView(avatarPreview, avatarLayout)
        AvatarKit.into(avatarPreview, TokenStore.avatar(this), TokenStore.name(this))
        val hint = TextView(this)
        hint.text = "点击头像上传新头像"
        hint.typeface = font
        hint.setTextColor(0xffa5a5a5.toInt())
        hint.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x38", dp(13)).toFloat())
        hint.gravity = Gravity.CENTER
        hint.setPadding(0, dim("x20", dp(7)), 0, dim("x40", dp(14)))
        body!!.addView(
            hint, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        nicknameView = EditText(this)
        nicknameView!!.hint = "昵称"
        nicknameView!!.setText(TokenStore.name(this))
        nicknameView!!.gravity = Gravity.CENTER
        nicknameView!!.inputType = InputType.TYPE_CLASS_TEXT
        nicknameView!!.typeface = font
        nicknameView!!.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x50", dp(17)).toFloat())
        addField(nicknameView!!)
        addInfo("邮箱：" + shown(TokenStore.email(this)) + "（不可修改）")
        addInfo("登录后可使用 AI 赏析、云端阅读历史等功能；本地收藏仍只保存在本机，不会自动上传云端。")
        addButton("保存更改", "save")
        addButton("退出登录", "logout")
    }

    private fun renderLogin() {
        addHeading("登录诗文")
        addInfo("使用新站（chinesepoetry.space）账户。登录后可用 AI 赏析、云端阅读历史等；不登录不影响浏览诗词。")
        emailView = field(
            "邮箱",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, "email"
        )
        passwordView = field("密码", passwordInputType(), "password")
        applyPasswordStyle(passwordView!!)
        addAgreeRow()
        addButton("登 录", "login")
        addLink("没有账户？注册新账户", "toRegister")
    }

    private fun renderRegister() {
        addHeading("注册新账户")
        addInfo("邮箱、密码、确认密码、昵称均为必填；密码至少 6 位。")
        emailView = field(
            "邮箱（必填）",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, "email"
        )
        passwordView = field("密码（必填，至少 6 位）", passwordInputType(), "password")
        applyPasswordStyle(passwordView!!)
        passwordAgainView = field("确认密码（必填，需与密码一致）", passwordInputType(), "confirm")
        applyPasswordStyle(passwordAgainView!!)
        nameView = field("昵称（必填）", InputType.TYPE_CLASS_TEXT, "name")
        addAgreeRow()
        addButton("注 册", "register")
        addLink("已有账户？返回登录", "toLogin")
    }

    /** 登录/注册前的协议勾选行（勾选后才能提交；《用户协议》《隐私协议》可点开阅读）。 */
    private fun addAgreeRow() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dim("x30", dp(10)), 0, dim("x30", dp(10)), dim("x20", dp(7)))
        val box = CheckBox(this)
        agreeBox = box
        // v288：夜间主题的 CheckBox 默认取主题描边色（近黑），黑底上勾选框与对勾都看不见，显式着色。
        box.buttonTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            if (LoginEntry.nightOn()) {
                intArrayOf(0xffcead53.toInt(), 0xffb9b9b9.toInt())
            } else {
                intArrayOf(0xffa8862f.toInt(), 0xff3d3d3d.toInt())
            }
        )
        row.addView(
            box, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val label = TextView(this)
        val span = SpannableString("同意《用户协议》与《隐私协议》")
        span.setSpan(object : ClickableSpan() {
            override fun onClick(widget: View) {
                AgreementActivity.open(this@LoginActivity, "user_agreement", "用户协议")
            }
        }, 2, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        span.setSpan(object : ClickableSpan() {
            override fun onClick(widget: View) {
                AgreementActivity.open(this@LoginActivity, "privacy_policy", "隐私协议")
            }
        }, 9, 15, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        label.text = span
        label.movementMethod = LinkMovementMethod.getInstance()
        label.highlightColor = 0x00000000
        label.typeface = font
        label.setTextColor(LoginEntry.nightTitle(this))
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x38", dp(13)).toFloat())
        row.addView(
            label, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        body!!.addView(
            row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    /** 密码框：默认全掩码（输入后 1 秒临时显示末位），右侧小眼睛切换明文/掩码。 */
    private fun applyPasswordStyle(field: EditText) {
        val mask = RevealMask(field)
        field.transformationMethod = mask
        field.addTextChangedListener(mask)
        val eyeOpen = EyeIcon(true)
        val eyeShut = EyeIcon(false)
        field.setCompoundDrawablesWithIntrinsicBounds(null, null, eyeShut, null)
        field.compoundDrawablePadding = dp(8)
        field.setOnTouchListener(object : View.OnTouchListener {
            var shown = false
            override fun onTouch(view: View, event: MotionEvent): Boolean {
                if (event.actionMasked != MotionEvent.ACTION_UP) return false
                val right = field.compoundDrawables[2] ?: return false
                val hitLeft = field.width - field.paddingRight - right.intrinsicWidth - dp(12).toFloat()
                if (event.x < hitLeft) return false
                shown = !shown
                field.transformationMethod = if (shown) null else mask
                field.setCompoundDrawablesWithIntrinsicBounds(
                    null, null, if (shown) eyeOpen else eyeShut, null
                )
                field.setSelection(field.text.length)
                return true
            }
        })
    }

    /** 表单输入框：tag 标角色；改输入自动消红；焦点切走立即校验该栏。 */
    private fun field(hintText: String, inputType: Int, role: String): EditText {
        val view = EditText(this)
        view.hint = hintText
        view.inputType = inputType
        view.tag = role
        view.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) {
                unmarkTyped()
            }
        })
        view.setOnFocusChangeListener { v, hasFocus ->
            if (!hasFocus) checkOnLeave(v as EditText, role)
        }
        addField(view)
        return view
    }

    /** v289：夜间把输入框背景（下缘线）着色为灰色，日间保持主题默认。 */
    private fun applyNightFieldTint(field: EditText) {
        if (LoginEntry.nightOn()) {
            field.backgroundTintList = ColorStateList.valueOf(0xff8a8a8a.toInt())
        }
    }

    /** 离开输入框即校验：已输入内容不合规则标红提示；空值留到提交时统一校验。 */
    private fun checkOnLeave(field: EditText?, role: String) {
        if (field == null) return
        unmark(field)
        val value = field.text.toString().trim { it <= ' ' }
        if (value.isEmpty()) return
        if ("email" == role) {
            if (!emailLooksValid(value)) markInvalid(field, "邮箱格式不正确（如 name@mail.com）")
        } else if ("password" == role) {
            if (registerMode && field.text.length < 6) {
                markInvalid(field, "密码至少需要 6 位")
            }
        } else if ("confirm" == role) {
            if (passwordView != null
                && field.text.toString() != passwordView!!.text.toString()
            ) {
                markInvalid(field, "两次输入的密码不一致")
            }
        }
    }

    /** 用户修改任一标红输入框时立即恢复原样式。 */
    private fun unmarkTyped() {
        unmarkIfNeeded(emailView)
        unmarkIfNeeded(passwordView)
        unmarkIfNeeded(passwordAgainView)
        unmarkIfNeeded(nameView)
    }

    private fun unmarkIfNeeded(field: EditText?) {
        if (field != null && originalBackgrounds.containsKey(field)) unmark(field)
    }

    override fun onClick(view: View) {
        val tag = view.tag.toString()
        if ("back" == tag) {
            finish()
            return
        }
        if ("pick" == tag) {
            pickImage()
            return
        }
        if ("toRegister" == tag) {
            registerMode = true
            render()
            return
        }
        if ("toLogin" == tag) {
            registerMode = false
            render()
            return
        }
        if ("logout" == tag) {
            TokenStore.clear(this)
            registerMode = false
            GwToast.show(this, "已退出登录")
            render()
            return
        }
        if ("save" == tag) {
            saveProfile()
            return
        }
        if ("login" == tag) {
            submit(false)
            return
        }
        if ("register" == tag) {
            submit(true)
            return
        }
    }

    /** 相册选图 → 裁剪页。 */
    private fun pickImage() {
        if (busy) return
        try {
            val picker = Intent(Intent.ACTION_GET_CONTENT)
            picker.addCategory(Intent.CATEGORY_OPENABLE)
            picker.type = "image/*"
            startActivityForResult(Intent.createChooser(picker, "选择头像图片"), PICK_IMAGE)
        } catch (noPicker: Throwable) {
            GwToast.show(this, "此设备无法打开图片选择器。")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        if (requestCode == PICK_IMAGE && data.data != null) {
            val crop = Intent(this, AvatarCropActivity::class.java)
            crop.putExtra(AvatarCropActivity.EXTRA_SOURCE, data.data.toString())
            startActivityForResult(crop, CROP_IMAGE)
            return
        }
        if (requestCode == CROP_IMAGE) {
            val path = data.getStringExtra(AvatarCropActivity.EXTRA_PATH)
            if (path != null && path.isNotEmpty()) uploadCropped(path)
        }
    }

    /** 裁剪结果 → 上传图床 → 自动保存到用户资料并刷新界面。 */
    private fun uploadCropped(path: String) {
        setBusy(true)
        waitingLabel?.text = "正在上传头像…"
        Thread(Runnable {
            val file = File(path)
            try {
                val jpeg = read(file)
                val url = AvatarUpload.upload(jpeg)
                val nickname = currentNickname()
                val profile = PoetryApi(HttpTransport())
                    .updateProfile(if (nickname.isNotEmpty()) nickname else null, url)
                TokenStore.save(
                    this@LoginActivity, TokenStore.token(this@LoginActivity),
                    LegacyAdapter.text(profile, "email"),
                    LegacyAdapter.text(profile, "name"),
                    LegacyAdapter.text(profile, "avatar")
                )
                onUiThread("头像已更新。", true)
            } catch (failure: IOException) {
                onUiThread(PoetryApi.userMessage(failure), false)
            } finally {
                file.delete()
            }
        }, "cp-avatar-upload").start()
    }

    /** 上传时昵称取当前输入（空则保留原值交由服务端）。 */
    private fun currentNickname(): String {
        if (nicknameView != null) {
            val value = nicknameView!!.text.toString().trim { it <= ' ' }
            if (value.isNotEmpty()) return value
        }
        return TokenStore.name(this)
    }

    /** 保存昵称：PUT user/profile（头像不动），成功后更新本地登录态并重绘。 */
    private fun saveProfile() {
        if (busy) return
        val nickname = nicknameView!!.text.toString().trim { it <= ' ' }
        if (nickname.isEmpty()) {
            GwToast.show(this, "昵称不能为空。")
            return
        }
        setBusy(true)
        Thread(Runnable {
            try {
                val profile = PoetryApi(HttpTransport())
                    .updateProfile(nickname, null)
                TokenStore.save(
                    this@LoginActivity, TokenStore.token(this@LoginActivity),
                    LegacyAdapter.text(profile, "email"),
                    LegacyAdapter.text(profile, "name"),
                    LegacyAdapter.text(profile, "avatar")
                )
                onUiThread("已保存更改。", true)
            } catch (failure: IOException) {
                // token 失效时存储已被清除，回到登录表单。
                onUiThread(PoetryApi.userMessage(failure), true)
            }
        }, "cp-save-profile").start()
    }

    /**
     * 校验不通过：输入框变红并在框后弹出提示文字；修改输入即自动恢复。
     * 注意：换背景后必须显式恢复 padding，且不抢焦点（否则点不进其他输入框）。
     */
    private fun markInvalid(field: EditText?, message: String?) {
        if (field == null) return
        if (!originalBackgrounds.containsKey(field)) {
            originalBackgrounds[field] = field.background
        }
        val padLeft = field.paddingLeft
        val padTop = field.paddingTop
        val padRight = field.paddingRight
        val padBottom = field.paddingBottom
        val red = GradientDrawable()
        red.setColor(0x10ff3b30)
        red.setStroke(maxOf(2, dp(1)), 0xffff3b30.toInt())
        red.cornerRadius = dp(4).toFloat()
        // 标红期间不套夜间灰色着色，否则红线会被染灰
        field.backgroundTintList = null
        field.setBackgroundDrawable(red)
        field.setPadding(padLeft, padTop, padRight, padBottom)
        field.error = message
    }

    /** 恢复输入框原样式（校验通过或用户修改输入时）。 */
    private fun unmark(field: EditText?) {
        if (field == null) return
        val original = originalBackgrounds.remove(field)
        if (original != null) {
            val padLeft = field.paddingLeft
            val padTop = field.paddingTop
            val padRight = field.paddingRight
            val padBottom = field.paddingBottom
            field.setBackgroundDrawable(original)
            field.setPadding(padLeft, padTop, padRight, padBottom)
            applyNightFieldTint(field)
        }
        field.error = null
    }

    /** 邮箱/密码校验：返回 true 表示通过；不通过的框标红并提示。 */
    private fun validateAccount(register: Boolean, account: String, password: String): Boolean {
        if (account.isEmpty()) {
            markInvalid(emailView, "请输入邮箱")
            return false
        }
        if (!emailLooksValid(account)) {
            markInvalid(emailView, "邮箱格式不正确（如 name@mail.com）")
            return false
        }
        if (password.isEmpty()) {
            markInvalid(passwordView, "请输入密码")
            return false
        }
        if (register && password.length < 6) {
            markInvalid(passwordView, "密码至少需要 6 位")
            return false
        }
        return true
    }

    private fun submit(register: Boolean) {
        if (busy) return
        if (agreeBox != null && !agreeBox!!.isChecked) {
            GwToast.show(this, "请先勾选同意用户协议与隐私协议")
            return
        }
        val email = emailView!!.text.toString().trim { it <= ' ' }
        val password = passwordView!!.text.toString()
        unmark(emailView)
        unmark(passwordView)
        if (register) {
            unmark(passwordAgainView)
            unmark(nameView)
        }
        if (!validateAccount(register, email, password)) return
        val name: String
        if (register) {
            val confirmed = passwordAgainView!!.text.toString()
            if (password != confirmed) {
                markInvalid(passwordAgainView, "两次输入的密码不一致")
                return
            }
            name = nameView!!.text.toString().trim { it <= ' ' }
            if (name.isEmpty()) {
                markInvalid(nameView, "昵称不能为空")
                return
            }
        } else {
            name = ""
        }
        setBusy(true)
        Thread(Runnable {
            try {
                val api = PoetryApi(HttpTransport())
                val data = if (register) api.register(email, password, name) else api.login(email, password)
                val token = LegacyAdapter.text(data, "token")
                if (token.isEmpty()) throw IOException("服务器未返回 token。")
                val user = data.optJSONObject("user")
                TokenStore.save(
                    this@LoginActivity, token,
                    if (user == null) email else LegacyAdapter.text(user, "email"),
                    if (user == null) "" else LegacyAdapter.text(user, "name"),
                    if (user == null) "" else LegacyAdapter.text(user, "avatar")
                )
                onUiThread("登录成功，已开启云端功能。", true)
            } catch (failure: IOException) {
                // 服务端校验错误（如邮箱格式）直接标到账号框，其余走 Toast。
                runOnUiThread {
                    setBusy(false)
                    if (failure is PoetryApi.ApiException
                        && failure.code == "VALIDATION_ERROR"
                    ) {
                        markInvalid(emailView, failure.message)
                    } else {
                        GwToast.show(this@LoginActivity, PoetryApi.userMessage(failure), Toast.LENGTH_LONG)
                    }
                }
            }
        }, "cp-login").start()
    }

    private fun setBusy(value: Boolean) {
        busy = value
        setButtonsEnabled(body!!, !value)
        waiting?.visibility = if (value) View.VISIBLE else View.GONE
        if (!value) waitingLabel?.text = "请稍候…"
    }

    private fun onUiThread(message: String, rerender: Boolean) {
        runOnUiThread {
            setBusy(false)
            GwToast.show(this@LoginActivity, message, Toast.LENGTH_LONG)
            if (rerender) render()
        }
    }

    private fun addHeading(text: String) {
        val view = TextView(this)
        view.text = text
        view.typeface = font
        view.setTextColor(LoginEntry.nightTitle(this))
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x50", dp(17)).toFloat())
        view.setPadding(0, 0, 0, dim("x30", dp(10)))
        body!!.addView(view)
    }

    private fun addInfo(text: String) {
        val view = TextView(this)
        view.text = text
        view.typeface = font
        view.setTextColor(0xff8a8a8a.toInt())
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x38", dp(13)).toFloat())
        view.setLineSpacing(dp(3).toFloat(), 1f)
        view.setPadding(0, 0, 0, dim("x24", dp(8)))
        body!!.addView(view)
    }

    /** 底部切换链接（登录↔注册）。 */
    private fun addLink(text: String, tag: String) {
        val view = TextView(this)
        view.text = text
        view.tag = tag
        view.setOnClickListener(this)
        view.typeface = font
        view.setTextColor(0xffa8862f.toInt())
        view.gravity = Gravity.CENTER
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x44", dp(15)).toFloat())
        view.setPadding(0, dim("x40", dp(14)), 0, 0)
        body!!.addView(
            view, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun addField(field: EditText) {
        field.setTextColor(LoginEntry.nightTitle(this))
        field.typeface = font
        field.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x44", dp(15)).toFloat())
        field.isSingleLine = true
        // v289：夜间只把下缘线提亮成灰色（形态与日间完全一致：仍是「只有下缘线」），提示字同理提亮。
        applyNightFieldTint(field)
        if (LoginEntry.nightOn()) field.setHintTextColor(0xff8a8a8a.toInt())
        body!!.addView(
            field, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun addButton(label: String, tag: String) {
        val button = Button(this)
        button.text = label
        button.tag = tag
        button.setOnClickListener(this)
        button.typeface = font
        // v316：账户页所有按钮复用 FAB 展开项同款淡青液态玻璃胶囊（与「检索」「筛选」同源）。
        button.setTextColor(resources.getColor(R.color.ui_cyan_on_surface))
        button.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x44", dp(15)).toFloat())
        button.setBackgroundResource(R.drawable.home_pill_glass_pressable)
        button.backgroundTintList = null
        button.stateListAnimator = null
        button.minHeight = 0
        button.minWidth = 0
        // v314：与检索页「检索」胶囊同宽同高（96×56dp），水平居中。
        val layout = LinearLayout.LayoutParams(GwUi.buttonWidth(this), GwUi.buttonSide(this))
        layout.gravity = Gravity.CENTER_HORIZONTAL
        layout.topMargin = dim("x30", dp(10))
        body!!.addView(button, layout)
    }

    /** 转圈等待行：请求期间可见，文案可换（上传头像等）。 */
    private fun waitingRow(): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
        row.visibility = View.GONE
        row.setPadding(0, dim("x30", dp(10)), 0, 0)
        val spinner = ProgressBar(this)
        spinner.isIndeterminate = true
        row.addView(
            spinner, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        waitingLabel = TextView(this)
        waitingLabel!!.text = "请稍候…"
        waitingLabel!!.typeface = font
        waitingLabel!!.setTextColor(0xff8a8a8a.toInt())
        waitingLabel!!.setTextSize(TypedValue.COMPLEX_UNIT_PX, dim("x38", dp(13)).toFloat())
        waitingLabel!!.setPadding(dim("x24", dp(8)), 0, 0, 0)
        row.addView(
            waitingLabel, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        return row
    }

    private fun dim(name: String, fallback: Int) = GwRes.dim(this, name, fallback)

    private fun statusBarHeight(): Int {
        try {
            val id = resources.getIdentifier("status_bar_height", "dimen", "android")
            if (id != 0) return resources.getDimensionPixelSize(id)
        } catch (ignored: Throwable) {
            // 退回默认估值。
        }
        return dp(24)
    }

    private fun dp(value: Int): Int = Math.round(value * resources.displayMetrics.density)

    /** 自绘眼睛图标：睁眼 = 杏仁轮廓 + 实心瞳孔；闭眼 = 轮廓 + 斜杠。纯 Path 绘制，任意 API 可用。 */
    private class EyeIcon(private val open: Boolean) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val sizePx: Int
        private val strokePx: Float

        init {
            val density = Resources.getSystem().displayMetrics.density
            sizePx = Math.round(22f * density)
            strokePx = maxOf(1.5f, 1.6f * density)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = strokePx
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = 0xff9a9a9a.toInt()
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0 || h <= 0) return
            val cx = w / 2f
            val cy = h / 2f
            val eye = Path()
            eye.moveTo(w * 0.06f, cy)
            eye.quadTo(cx, -h * 0.14f, w * 0.94f, cy)
            eye.quadTo(cx, h * 1.14f, w * 0.06f, cy)
            eye.close()
            canvas.drawPath(eye, paint)
            if (open) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, minOf(w, h) * 0.17f, paint)
                paint.style = Paint.Style.STROKE
            } else {
                canvas.drawLine(w * 0.24f, h * 0.8f, w * 0.78f, h * 0.2f, paint)
            }
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
            invalidateSelf()
        }

        override fun setColorFilter(filter: ColorFilter?) {
            paint.colorFilter = filter
            invalidateSelf()
        }

        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        override fun getIntrinsicWidth(): Int = sizePx
        override fun getIntrinsicHeight(): Int = sizePx
    }

    /** 掩码变换：全部显示为 •，输入使长度增加后 1 秒内临时显示最后一个字符。 */
    private class RevealMask(private val field: EditText) :
        TransformationMethod, TextWatcher, Runnable {
        private var revealing = false
        private var lastLength = 0

        override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(text: Editable) {
            val grew = text.length > lastLength
            lastLength = text.length
            if (grew) {
                revealing = true
                field.removeCallbacks(this)
                field.postDelayed(this, 1000)
                field.invalidate()
            }
        }

        override fun run() {
            revealing = false
            field.invalidate()
        }

        override fun getTransformation(source: CharSequence, view: View): CharSequence {
            return Masked(source, this)
        }

        override fun onFocusChanged(
            view: View, source: CharSequence,
            focused: Boolean, direction: Int, previouslyFocusedRect: Rect?
        ) {
        }

        private class Masked(private val source: CharSequence, private val mask: RevealMask) :
            CharSequence {
            override val length: Int
                get() = source.length

            override fun get(index: Int): Char {
                if (index < 0 || index >= source.length) return '•'
                return if (mask.revealing && index == source.length - 1) source[index] else '•'
            }

            override fun subSequence(startIndex: Int, endIndex: Int): CharSequence {
                return source.subSequence(startIndex, endIndex)
            }

            override fun toString(): String {
                val builder = StringBuilder()
                for (i in source.indices) builder.append(get(i))
                return builder.toString()
            }
        }
    }

    companion object {
        private const val PICK_IMAGE = 46001
        private const val CROP_IMAGE = 46002

        /** 密码框输入类型：掩码由自绘 RevealMask 处理，不走系统 textPassword。 */
        private fun passwordInputType(): Int {
            return InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }

        private fun emailLooksValid(value: String): Boolean {
            val at = value.indexOf('@')
            return at >= 1 && value.indexOf('.', at) >= at + 2
                && value.lastIndexOf('.') != value.length - 1
        }

        private fun read(file: File): ByteArray {
            val input = FileInputStream(file)
            try {
                val out = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    out.write(chunk, 0, read)
                }
                return out.toByteArray()
            } finally {
                input.close()
            }
        }

        private fun setButtonsEnabled(group: ViewGroup, enabled: Boolean) {
            for (i in 0 until group.childCount) {
                val child = group.getChildAt(i)
                if (child is Button) child.isEnabled = enabled
                else if (child is ViewGroup) setButtonsEnabled(child, enabled)
            }
        }

        private fun shown(value: String): String {
            return if (value.isEmpty()) "（未设置）" else value
        }
    }
}
