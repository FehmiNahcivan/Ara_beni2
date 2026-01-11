package com.example.ara_beni // BURAYI KENDİ PAKET İSMİN YAP

import android.content.Context
import android.graphics.Color
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.Locale

class MainActivity : AppCompatActivity() {

    // Arayüz
    private lateinit var durumYazisi: TextView
    private lateinit var txtSure: TextView
    private lateinit var arkaPlan: ConstraintLayout
    private lateinit var btnCevapla: Button
    private lateinit var btnReddet: Button
    private lateinit var btnKapat: Button

    // Firebase
    private lateinit var database: DatabaseReference
    private lateinit var pcDurumRef: DatabaseReference // PC'nin durumunu dinleyen
    private lateinit var mobilDurumRef: DatabaseReference // Bizim durumumuzu yazan

    // Medya
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var caliyorMu = false

    // Sayaç
    private var saniyeSayaci = 0
    private var handler = Handler(Looper.getMainLooper())
    private var runnable: Runnable = object : Runnable {
        override fun run() {
            saniyeSayaci++
            val dakika = saniyeSayaci / 60
            val saniye = saniyeSayaci % 60
            txtSure.text = String.format(Locale.getDefault(), "%02d:%02d", dakika, saniye)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Tanımlamalar
        durumYazisi = findViewById(R.id.textViewDurum)
        txtSure = findViewById(R.id.txtSure)
        arkaPlan = findViewById(R.id.anaEkran)
        btnCevapla = findViewById(R.id.btnCevapla)
        btnReddet = findViewById(R.id.btnReddet)
        btnKapat = findViewById(R.id.btnKapat)

        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

        // FIREBASE BAĞLANTILARI
        try {
            // 1. "durum" -> PC bize "CALIYOR" derse buraya yazar.
            pcDurumRef = FirebaseDatabase.getInstance().getReference("durum")

            // 2. "mobil_durum" -> Biz uygulamayı açınca buraya yazarız.
            mobilDurumRef = FirebaseDatabase.getInstance().getReference("mobil_durum")

            // UYGULAMA AÇILDIĞI AN SİNYAL GÖNDER!
            // Unity bunu görünce oyundaki karakter telefonu eline alacak.
            mobilDurumRef.setValue("ONLINE")
            durumYazisi.text = "SİSTEM BAĞLANDI...\nVERİ AKIŞI BEKLENİYOR"

            veritabaniDinle()

        } catch (e: Exception) {
            durumYazisi.text = "BAĞLANTI HATASI:\n${e.message}"
        }

        // --- BUTONLAR ---
        btnCevapla.setOnClickListener {
            zilSesiniDurdur()
            pcDurumRef.setValue("ACILDI") // PC'ye haber ver

            durumYazisi.text = "/// BAĞLANTI KURULDU ///"
            durumYazisi.setTextColor(Color.GREEN) // Yazıyı Yeşil yap

            btnCevapla.visibility = View.GONE
            btnReddet.visibility = View.GONE
            btnKapat.visibility = View.VISIBLE

            sayaciBaslat()
        }

        btnReddet.setOnClickListener {
            zilSesiniDurdur()
            pcDurumRef.setValue("REDDEDILDI")
            ekraniNormaleDonder("BAĞLANTI REDDEDİLDİ")
        }

        btnKapat.setOnClickListener {
            pcDurumRef.setValue("KAPATTI")
            ekraniNormaleDonder("BAĞLANTI SONLANDI")
        }
    }

    // Uygulama tamamen kapanırsa (Back tuşu veya kapatma)
    override fun onDestroy() {
        super.onDestroy()
        // Uygulamadan çıkınca "OFFLINE" yazalım ki oyun anlasın
        mobilDurumRef.setValue("OFFLINE")
    }

    private fun veritabaniDinle() {
        pcDurumRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val gelenDurum = snapshot.getValue(String::class.java)

                if (gelenDurum == "CALIYOR") {
                    aramaGeldiEkrani()
                } else if (gelenDurum == "KAPANDI") {
                    zilSesiniDurdur()
                    ekraniNormaleDonder("KARŞI TARAF KAPATTI")
                }
            }

            override fun onCancelled(error: DatabaseError) { }
        })
    }

    private fun aramaGeldiEkrani() {
        if (!caliyorMu) {
            durumYazisi.text = "!!! TEHLİKE !!!\nGELEN ARAMA"
            durumYazisi.setTextColor(Color.RED)

            // Arka planı koyu kırmızı yapmıyoruz, atmosfer bozulmasın
            // Sadece butonları açıyoruz
            btnCevapla.visibility = View.VISIBLE
            btnReddet.visibility = View.VISIBLE
            btnKapat.visibility = View.GONE

            zilSesiniCal()
        }
    }

    private fun ekraniNormaleDonder(yazi: String) {
        durumYazisi.text = yazi
        durumYazisi.setTextColor(Color.parseColor("#FF0000")) // Tekrar kırmızı yap

        btnCevapla.visibility = View.GONE
        btnReddet.visibility = View.GONE
        btnKapat.visibility = View.GONE
        sayaciDurdur()
    }

    // --- MEDYA (AYNI KALDI) ---
    private fun sayaciBaslat() {
        saniyeSayaci = 0
        txtSure.text = "00:00"
        txtSure.visibility = View.VISIBLE
        handler.post(runnable)
    }

    private fun sayaciDurdur() {
        handler.removeCallbacks(runnable)
        txtSure.visibility = View.INVISIBLE
    }

    private fun zilSesiniCal() {
        if (caliyorMu) return
        caliyorMu = true
        try {
            val zilSesiUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            mediaPlayer = MediaPlayer.create(this, zilSesiUri)
            mediaPlayer?.isLooping = true
            mediaPlayer?.start()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 1000, 1000), 0))
            } else {
                vibrator?.vibrate(longArrayOf(0, 1000, 1000), 0)
            }
        } catch (e: Exception) { }
    }

    private fun zilSesiniDurdur() {
        caliyorMu = false
        try {
            mediaPlayer?.stop(); mediaPlayer?.release(); mediaPlayer = null; vibrator?.cancel()
        } catch (e: Exception) { }
    }
}