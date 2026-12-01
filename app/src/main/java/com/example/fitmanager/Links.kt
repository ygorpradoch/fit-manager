package com.example.fitmanager

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast

// Abre um link (por exemplo, o vídeo do YouTube) no app ou navegador do celular
fun abrirLink(tela: Activity, link: String) {
    try {
        tela.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(tela, "Não foi possível abrir o link", Toast.LENGTH_SHORT).show()
    }
}
