package com.example.fitmanager

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.ImageView
import java.io.ByteArrayOutputStream


object FotoPerfil {

    fun converterParaTexto(tela: Activity, uri: Uri): String? {
        val opcoes = BitmapFactory.Options()
        opcoes.inSampleSize = 4 // lê a imagem em 1/4 do tamanho, para gastar menos memória

        val original = tela.contentResolver.openInputStream(uri).use {
            BitmapFactory.decodeStream(it, null, opcoes)
        } ?: return null

        val escala = 256f / maxOf(original.width, original.height)
        val largura = (original.width * escala).toInt()
        val altura = (original.height * escala).toInt()
        val reduzida = Bitmap.createScaledBitmap(original, largura, altura, true)

        val saida = ByteArrayOutputStream()
        reduzida.compress(Bitmap.CompressFormat.JPEG, 80, saida)
        return Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)
    }

    // Transforma o texto de volta em imagem e mostra no ImageView
    fun mostrar(imagem: ImageView?, texto: String?) {
        if (imagem == null || texto.isNullOrEmpty()) return
        val bytes = Base64.decode(texto, Base64.NO_WRAP)
        imagem.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
    }
}