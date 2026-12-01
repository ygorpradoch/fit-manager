package com.example.fitmanager

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

// APENAS PARA DEMONSTRAÇÃO: cria dados de exemplo numa coleção vazia, uma única vez.
// O "marcador" fica gravado no documento de quem criou (usuarios/{uid}), então se o admin apagar
// tudo depois, os exemplos NÃO voltam.
object ExemplosIniciais {

    private val emAndamento = mutableSetOf<String>()

    fun criarUmaVez(
        marcador: String,
        colecao: CollectionReference,
        itens: Map<String, Map<String, Any>>
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (!emAndamento.add(marcador)) return

        val db = FirebaseFirestore.getInstance()
        val refUsuario = db.collection("usuarios").document(uid)

        refUsuario.get()
            .addOnSuccessListener { usuario ->
                // Já criou os exemplos em algum momento: não cria de novo
                if (usuario.getBoolean(marcador) == true) return@addOnSuccessListener

                val lote = db.batch()
                itens.forEach { (id, dados) -> lote.set(colecao.document(id), dados) }
                lote.set(refUsuario, mapOf(marcador to true), SetOptions.merge())
                lote.commit().addOnFailureListener { e ->
                    emAndamento.remove(marcador)
                    Log.e("FIREBASE", "Erro ao criar os exemplos ($marcador)", e)
                }
            }
            .addOnFailureListener { e ->
                emAndamento.remove(marcador)
                Log.e("FIREBASE", "Erro ao verificar os exemplos ($marcador)", e)
            }
    }
}
