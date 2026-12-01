package com.example.fitmanager

import android.app.Activity
import android.app.Dialog
import android.view.ViewGroup
import android.widget.Toast


object Popups {


    fun criar(tela: Activity, layout: Int): Dialog {
        val popup = Dialog(tela)
        popup.setContentView(layout)
        popup.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val largura = (tela.resources.displayMetrics.widthPixels * 0.9).toInt()
        popup.window?.setLayout(largura, ViewGroup.LayoutParams.WRAP_CONTENT)
        return popup
    }


    fun avisarErro(tela: Activity, erro: Exception) {
        Toast.makeText(tela, "Erro: ${erro.message}", Toast.LENGTH_LONG).show()
    }
}