package com.example.fitmanager

import com.google.firebase.firestore.DocumentSnapshot

// Um aparelho guardado na coleção "aparelhos" do Firestore
data class Aparelho(
    val id: String,
    val nome: String,
    val tipo: String,
    val status: String
) {
    companion object {
        // Converte um documento do Firestore em Aparelho
        fun de(doc: DocumentSnapshot): Aparelho = Aparelho(
            id = doc.id,
            nome = doc.getString("nome").orEmpty(),
            tipo = doc.getString("tipo").orEmpty(),
            status = doc.getString("status").orEmpty()
        )
    }
}
