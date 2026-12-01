package com.example.fitmanager

import android.app.Activity
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding


object BarrasDoSistema {

    fun ajustar(tela: Activity, cabecalho: View, barraInferior: View?) {
        val raiz = tela.findViewById<View>(R.id.main)
        val espacoOriginalTopo = cabecalho.paddingTop
        val espacoOriginalBase = barraInferior?.paddingBottom ?: 0

        ViewCompat.setOnApplyWindowInsetsListener(raiz) { _, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            cabecalho.updatePadding(top = espacoOriginalTopo + barras.top)
            barraInferior?.updatePadding(bottom = espacoOriginalBase + barras.bottom)
            insets
        }
    }
}