package com.example.walletquick

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private data class PaymentOption(val wallet: String, val action: String, val template: String, val color: Int)
    private data class Tx(val wallet: String, val kind: String, val phone: String, val amount: String, val date: Long)
    private lateinit var phoneInput: EditText
    private lateinit var amountInput: EditText
    private lateinit var formArea: LinearLayout
    private lateinit var content: LinearLayout
    private var selectedOption: PaymentOption? = null
    private var lang = "ar"
    private val prefs by lazy { getSharedPreferences("ussd_pay", MODE_PRIVATE) }
    private val permissionCode = 4102
    private val contactCode = 4103
    private val ink = Color.rgb(20, 35, 70)
    private val muted = Color.rgb(100, 116, 145)
    private val blue = Color.rgb(16, 87, 205)
    private val green = Color.rgb(67, 190, 126)
    private val line = Color.rgb(220, 228, 244)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lang = prefs.getString("lang", "ar") ?: "ar"
        window.statusBarColor = Color.rgb(54, 36, 150)
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        buildScreen()
    }

    private fun t(ar: String, en: String) = if (lang == "ar") ar else en
    private fun buildScreen() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(243,246,255)) }
        val scroll = ScrollView(this).apply { isFillViewport = true; clipToPadding = false; setPadding(dp(15), dp(12), dp(15), dp(22)); setBackgroundResource(R.drawable.app_background) }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = if (lang == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR }
        scroll.addView(content)
        content.addView(buildHeader())
        content.addView(section(t("اختر المحفظة", "Choose wallet")), margins(18,9))
        content.addView(walletCard("جوال باي", "Jawwal Pay", R.drawable.jawwal_pay, Color.rgb(104,190,49), "*268*1*{PHONE}*{AMOUNT}#", "*268*2*{PHONE}*{AMOUNT}#"), margins(bottom=10))
        content.addView(walletCard("بال باي", "PalPay", R.drawable.palpay, Color.rgb(190,31,142), "*370*1*1*{PHONE}*{AMOUNT}#", "*370*2*{PHONE}*{AMOUNT}#"), margins(bottom=12))
        formArea = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(formArea)
        formArea.addView(emptyState())
        content.addView(section(t("الأرقام المفضلة", "Favorite numbers")), margins(20,8))
        val favRow = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        favRow.addView(actionChip(t("★ عرض المفضلة", "★ Favorites"), blue) { showFavorites() }, LinearLayout.LayoutParams(0,dp(46),1f))
        favRow.addView(actionChip(t("＋ إضافة رقم", "＋ Add number"), green) { addFavoriteDialog() }, LinearLayout.LayoutParams(0,dp(46),1f).apply { marginStart=dp(8) })
        content.addView(favRow)
        content.addView(section(t("سجل الحركات", "Transaction history")), margins(20,8))
        content.addView(historyPanel())
        content.addView(TextView(this).apply { text="USSD PAY"; textSize=13f; setTextColor(muted); gravity=Gravity.CENTER; setPadding(0,dp(22),0,dp(12)); letterSpacing=.18f })
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
    }

    private fun buildHeader(): View {
        val card = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(18),dp(16),dp(18),dp(17)); background=GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(24,32,115),Color.rgb(70,28,177),Color.rgb(0,133,208))).apply { cornerRadius=dp(25).toFloat() } }
        val top=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        val logo=ImageView(this).apply { setImageResource(R.drawable.ussd_pay_icon); scaleType=ImageView.ScaleType.CENTER_CROP }
        top.addView(logo,LinearLayout.LayoutParams(dp(54),dp(54)))
        val title=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(12),0,0,0) }
        title.addView(TextView(this).apply { text="USSD PAY"; textSize=23f; setTextColor(Color.WHITE); setTypeface(null,Typeface.BOLD); letterSpacing=.04f })
        title.addView(TextView(this).apply { text=t("تحويل ودفع بسهولة وأمان", "Fast and easy wallet payments"); textSize=12f; setTextColor(Color.rgb(224,231,255)) })
        top.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        top.addView(actionChip(if(lang=="ar") "EN" else "عربي", Color.rgb(255,255,255)) { lang=if(lang=="ar") "en" else "ar"; prefs.edit().putString("lang",lang).apply(); buildScreen() }.apply { setTextColor(blue) },wrap())
        card.addView(top)
        card.addView(TextView(this).apply { text=t("اختر الخدمة، أدخل البيانات، ثم أكمل التأكيد عبر المحفظة.","Choose a service, enter details, then confirm in your wallet."); textSize=12f; setTextColor(Color.rgb(231,236,255)); setPadding(0,dp(13),0,0) })
        return card
    }

    private fun walletCard(ar:String,en:String,logoId:Int,color:Int,friend:String,merchant:String):View {
        val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(13),dp(12),dp(13),dp(13)); background=rounded(Color.WHITE,20,line) }
        val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        val logo=ImageView(this).apply { setImageResource(logoId); scaleType=ImageView.ScaleType.CENTER_CROP }
        row.addView(logo,LinearLayout.LayoutParams(dp(58),dp(58)))
        row.addView(TextView(this).apply { text=if(lang=="ar") ar else en; textSize=18f; setTextColor(ink); setTypeface(null,Typeface.BOLD); setPadding(dp(11),0,0,0) },LinearLayout.LayoutParams(0,-2,1f))
        card.addView(row)
        val actions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        lateinit var friendBtn:TextView
        lateinit var merchantBtn:TextView
        friendBtn=selectButton(t("دفع لصديق","Pay a friend"),color){
            selectOption(PaymentOption(if(lang=="ar") ar else en,t("دفع لصديق","Pay a friend"),friend,color))
            friendBtnStyle(friendBtn,color,true); friendBtnStyle(merchantBtn,color,false)
        }
        merchantBtn=selectButton(t("دفع لتاجر","Pay a merchant"),color){
            selectOption(PaymentOption(if(lang=="ar") ar else en,t("دفع لتاجر","Pay a merchant"),merchant,color))
            friendBtnStyle(friendBtn,color,false); friendBtnStyle(merchantBtn,color,true)
        }
        actions.addView(friendBtn,LinearLayout.LayoutParams(0,dp(46),1f).apply{marginEnd=dp(5)})
        actions.addView(merchantBtn,LinearLayout.LayoutParams(0,dp(46),1f).apply{marginStart=dp(5)})
        card.addView(actions,margins(top=12))
        return card
    }

    private fun selectOption(option:PaymentOption) {
        selectedOption=option; formArea.removeAllViews()
        val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(16),dp(16),dp(16)); background=rounded(Color.WHITE,20,option.color) }
        card.addView(TextView(this).apply { text="${option.wallet}  •  ${option.action}"; textSize=17f; setTextColor(ink); setTypeface(null,Typeface.BOLD) })
        card.addView(field(t("رقم جوال المستفيد","Recipient mobile number")),margins(13,5))
        val phoneRow=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        phoneInput=input(t("05XXXXXXXX","05XXXXXXXX"),InputType.TYPE_CLASS_PHONE)
        phoneRow.addView(phoneInput,LinearLayout.LayoutParams(0,dp(52),1f))
        phoneRow.addView(actionChip(t("جهات الاتصال","Contacts"),blue){ pickContact() },LinearLayout.LayoutParams(wrapContent(),dp(52)).apply{marginStart=dp(6)})
        phoneRow.addView(actionChip("★",Color.rgb(245,181,42)){ saveFavorite(phoneInput.text.toString(),""); Toast.makeText(this,t("تم حفظ الرقم إن كان صحيحاً","Number saved if valid"),Toast.LENGTH_SHORT).show() },LinearLayout.LayoutParams(dp(50),dp(52)).apply{marginStart=dp(6)})
        card.addView(phoneRow)
        card.addView(field(t("المبلغ (شيكل)","Amount (ILS)")),margins(12,5))
        amountInput=input(t("أدخل المبلغ","Enter amount"),InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        card.addView(amountInput)
        val presets=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        listOf("5","10","20","50","100").forEach { n -> presets.addView(actionChip("₪ $n",Color.rgb(231,237,250)){amountInput.setText(n)},LinearLayout.LayoutParams(0,dp(39),1f).apply{marginEnd=dp(3);marginStart=dp(3)}) }
        card.addView(presets,margins(9,12))
        card.addView(actionChip(t("إنشاء الكود والاتصال  ☎","Generate code & call  ☎"),green){requestAndPlaceCall()},LinearLayout.LayoutParams(-1,dp(54)))
        card.addView(TextView(this).apply { text=t("راجع الرقم والمبلغ وأكمل التأكيد بنفسك داخل المحفظة.","Check the number and amount, then confirm yourself in the wallet."); textSize=11f; setTextColor(muted); gravity=Gravity.CENTER; setPadding(0,dp(10),0,0) })
        formArea.addView(card)
    }

    private fun historyPanel():View {
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(12),dp(12),dp(12));background=rounded(Color.WHITE,20,line)}
        val filters=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        val walletFilter=Spinner(this)
        walletFilter.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf(t("الكل","All wallets"),"Jawwal Pay","PalPay"))
        val kindFilter=Spinner(this)
        kindFilter.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf(t("كل العمليات","All payments"),t("صديق","Friend"),t("تاجر","Merchant")))
        filters.addView(walletFilter,LinearLayout.LayoutParams(0,dp(44),1f)); filters.addView(kindFilter,LinearLayout.LayoutParams(0,dp(44),1f).apply{marginStart=dp(7)})
        box.addView(filters)
        val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        fun refresh(){
            list.removeAllViews(); val w=walletFilter.selectedItemPosition; val k=kindFilter.selectedItemPosition
            val items=readTransactions().filter{(w==0)||(w==1&&it.wallet.contains("Jawwal"))||(w==2&&it.wallet.contains("Pal"))}.filter{(k==0)||(k==1&&it.kind.contains("friend",true))||(k==2&&it.kind.contains("merchant",true))}.reversed()
            if(items.isEmpty()) list.addView(TextView(this).apply{text=t("لا توجد حركات مسجلة بعد.","No transactions recorded yet.");setTextColor(muted);gravity=Gravity.CENTER;setPadding(0,dp(22),0,dp(18))})
            items.take(40).forEach{tx->
                val r=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(0,dp(10),0,dp(10))}
                val label=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL}
                label.addView(TextView(this@MainActivity).apply{text="${tx.wallet} · ${tx.kind}";setTextColor(ink);textSize=14f;setTypeface(null,Typeface.BOLD)})
                label.addView(TextView(this@MainActivity).apply{text="${tx.phone}  •  ${SimpleDateFormat("yyyy/MM/dd  HH:mm",Locale.getDefault()).format(Date(tx.date))}";setTextColor(muted);textSize=11f})
                r.addView(label,LinearLayout.LayoutParams(0,-2,1f));r.addView(TextView(this@MainActivity).apply{text="₪ ${tx.amount}";setTextColor(blue);textSize=15f;setTypeface(null,Typeface.BOLD)})
                list.addView(r);list.addView(View(this@MainActivity).apply{setBackgroundColor(line);layoutParams=LinearLayout.LayoutParams(-1,dp(1))})
            }
        }
        walletFilter.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onNothingSelected(p:AdapterView<*>?){};override fun onItemSelected(p:AdapterView<*>?,v:View?,pos:Int,id:Long)=refresh()}
        kindFilter.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onNothingSelected(p:AdapterView<*>?){};override fun onItemSelected(p:AdapterView<*>?,v:View?,pos:Int,id:Long)=refresh()}
        box.addView(list,margins(top=5)); refresh(); return box
    }

    private fun requestAndPlaceCall(){
        val op=selectedOption?:return; val phone=normalize(phoneInput.text.toString()); val amount=normalize(amountInput.text.toString()).replace(',','.')
        if(phone.length !in 7..15){phoneInput.error=t("أدخل رقم جوال صحيحاً","Enter a valid mobile number");return}
        val value=amount.toBigDecimalOrNull(); if(value==null||value<=BigDecimal.ZERO){amountInput.error=t("أدخل مبلغاً صحيحاً أكبر من صفر","Enter an amount greater than zero");return}
        val code=op.template.replace("{PHONE}",phone).replace("{AMOUNT}",amount)
        if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){requestPermissions(arrayOf(Manifest.permission.CALL_PHONE),permissionCode);return}
        saveTransaction(Tx(if(op.wallet.contains("Jawwal",true)||op.wallet.contains("جوال"))"Jawwal Pay" else "PalPay",if(op.action.contains("friend",true)||op.action.contains("صديق"))"friend" else "merchant",phone,amount,System.currentTimeMillis()))
        try{startActivity(Intent(Intent.ACTION_CALL).apply{data=Uri.parse("tel:${Uri.encode(code)}")})}catch(e:Exception){Toast.makeText(this,t("تعذر بدء اتصال USSD","Could not start USSD call"),Toast.LENGTH_LONG).show()}
    }
    private fun pickContact(){try{startActivityForResult(Intent(Intent.ACTION_PICK,ContactsContract.CommonDataKinds.Phone.CONTENT_URI),contactCode)}catch(e:Exception){Toast.makeText(this,t("تعذر فتح جهات الاتصال","Cannot open contacts"),Toast.LENGTH_SHORT).show()}}
    @Deprecated("legacy runtime permission callback")
    override fun onRequestPermissionsResult(requestCode:Int, permissions:Array<out String>, grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==permissionCode){
            if(grantResults.isNotEmpty() && grantResults[0]==PackageManager.PERMISSION_GRANTED) requestAndPlaceCall()
            else Toast.makeText(this,t("صلاحية الاتصال مطلوبة لتشغيل رمز USSD","Phone permission is required to run USSD"),Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("legacy contact picker callback") override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(requestCode==contactCode&&resultCode==RESULT_OK){data?.data?.let{uri->contentResolver.query(uri,arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),null,null,null)?.use{if(it.moveToFirst())phoneInput.setText(it.getString(0))}}}}
    private fun addFavoriteDialog(){val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),0)};val name=EditText(this).apply{hint=t("اسم المستفيد","Recipient name")};val number=EditText(this).apply{hint=t("رقم الجوال","Mobile number");inputType=InputType.TYPE_CLASS_PHONE};box.addView(name);box.addView(number);AlertDialog.Builder(this).setTitle(t("إضافة رقم مفضل","Add favorite number")).setView(box).setNegativeButton(t("إلغاء","Cancel"),null).setPositiveButton(t("حفظ","Save")){_,_->saveFavorite(number.text.toString(),name.text.toString())}.show()}
    private fun saveFavorite(raw:String,name:String){val n=normalize(raw);if(n.length !in 7..15){Toast.makeText(this,t("رقم غير صحيح","Invalid number"),Toast.LENGTH_SHORT).show();return};val a=readFavorites();if((0 until a.length()).any{a.optJSONObject(it)?.optString("phone")==n})return;a.put(JSONObject().put("phone",n).put("name",name));prefs.edit().putString("favorites",a.toString()).apply()}
    private fun showFavorites(){val a=readFavorites();if(a.length()==0){Toast.makeText(this,t("لا توجد أرقام مفضلة","No favorites yet"),Toast.LENGTH_SHORT).show();return};val labels=(0 until a.length()).map{val o=a.getJSONObject(it);"${o.optString("name").ifBlank{t("بدون اسم","No name")}}  ·  ${o.optString("phone")}"}.toTypedArray();AlertDialog.Builder(this).setTitle(t("الأرقام المفضلة","Favorite numbers")).setItems(labels){_,i->selectedOption?.let{phoneInput.setText(a.getJSONObject(i).optString("phone"))}?:Toast.makeText(this,t("اختر المحفظة وطريقة الدفع أولاً","Choose wallet and payment type first"),Toast.LENGTH_SHORT).show()}.setNeutralButton(t("حذف","Delete")){_,_->removeFavoriteDialog()}.setNegativeButton(t("إغلاق","Close"),null).show()}
    private fun removeFavoriteDialog(){val a=readFavorites();if(a.length()==0)return;val labels=(0 until a.length()).map{a.getJSONObject(it).optString("phone")}.toTypedArray();AlertDialog.Builder(this).setTitle(t("حذف رقم مفضل","Remove favorite")).setItems(labels){_,i->a.remove(i);prefs.edit().putString("favorites",a.toString()).apply()}.show()}
    private fun readFavorites()=try{JSONArray(prefs.getString("favorites","[]"))}catch(e:Exception){JSONArray()}
    private fun readTransactions():List<Tx>{val a=try{JSONArray(prefs.getString("history","[]"))}catch(e:Exception){JSONArray()};return (0 until a.length()).mapNotNull{try{val o=a.getJSONObject(it);Tx(o.getString("wallet"),o.getString("kind"),o.getString("phone"),o.getString("amount"),o.getLong("date"))}catch(e:Exception){null}}}
    private fun saveTransaction(tx:Tx){val a=JSONArray();(readTransactions()+tx).takeLast(150).forEach{a.put(JSONObject().put("wallet",it.wallet).put("kind",it.kind).put("phone",it.phone).put("amount",it.amount).put("date",it.date))};prefs.edit().putString("history",a.toString()).apply()}
    private fun normalize(s:String)=s.map{c->when(c){in '٠'..'٩'->('0'.code+c.code-'٠'.code).toChar();in '۰'..'۹'->('0'.code+c.code-'۰'.code).toChar();else->c}}.joinToString("").filter{it.isDigit()}
    private fun emptyState()=TextView(this).apply{text=t("اختر المحفظة وطريقة الدفع للمتابعة","Choose a wallet and payment type to continue");gravity=Gravity.CENTER;setTextColor(muted);textSize=14f;setPadding(dp(12),dp(24),dp(12),dp(24));background=rounded(Color.rgb(255,255,255),18,line)}
    private fun input(h:String,type:Int)=EditText(this).apply{hint=h;inputType=type;textSize=16f;setTextColor(ink);setHintTextColor(Color.rgb(150,160,183));setSingleLine(true);gravity=Gravity.CENTER_VERTICAL or if(lang=="ar") Gravity.RIGHT else Gravity.LEFT;setPadding(dp(13),0,dp(13),0);background=rounded(Color.rgb(249,251,255),13,line);filters=arrayOf(InputFilter.LengthFilter(18))}
    private fun field(s:String)=TextView(this).apply{text=s;textSize=13f;setTextColor(ink);setTypeface(null,Typeface.BOLD)}
    private fun section(s:String)=TextView(this).apply{text=s;textSize=16f;setTextColor(ink);setTypeface(null,Typeface.BOLD)}
    private fun friendBtnStyle(view:TextView,color:Int,selected:Boolean){
        view.background=rounded(if(selected) color else Color.WHITE,13, color)
        view.setTextColor(if(selected) Color.WHITE else color)
    }
    private fun selectButton(s:String,color:Int,action:()->Unit)=TextView(this).apply{text=s;textSize=13f;gravity=Gravity.CENTER;setTextColor(color);setTypeface(null,Typeface.BOLD);background=rounded(Color.WHITE,13,color);isClickable=true;isFocusable=true;setOnClickListener{action()};setPadding(dp(8),0,dp(8),0)}
    private fun actionChip(s:String,color:Int,action:()->Unit)=TextView(this).apply{text=s;textSize=13f;gravity=Gravity.CENTER;setTextColor(Color.WHITE);setTypeface(null,Typeface.BOLD);background=rounded(color,13);isClickable=true;isFocusable=true;setOnClickListener{action()};setPadding(dp(8),0,dp(8),0)}
    private fun rounded(fill:Int,r:Int,stroke:Int?=null)=GradientDrawable().apply{setColor(fill);cornerRadius=dp(r).toFloat();if(stroke!=null)setStroke(dp(1),stroke)}
    private fun dp(v:Int)=(v*resources.displayMetrics.density+.5f).toInt()
    private fun wrap()=LinearLayout.LayoutParams(-2,-2);private fun wrapContent()= -2
    private fun margins(top:Int=0,bottom:Int=0):LinearLayout.LayoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(top);bottomMargin=dp(bottom)}
}
