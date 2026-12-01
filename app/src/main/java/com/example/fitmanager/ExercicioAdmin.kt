package com.example.fitmanager

import com.google.firebase.firestore.DocumentSnapshot

// Um exercício do catálogo, guardado na coleção "exercicios" do Firestore
data class ExercicioAdmin(
    val id: String,
    val nome: String,
    val categorias: List<String>,
    val aparelho: String,
    val dificuldade: String,
    val instrucoes: String,
    val video: String
) {
    companion object {
        // Converte um documento do Firestore em ExercicioAdmin
        fun de(doc: DocumentSnapshot): ExercicioAdmin = ExercicioAdmin(
            id = doc.id,
            nome = doc.getString("nome").orEmpty(),
            categorias = (doc.get("categorias") as? List<*>).orEmpty().filterIsInstance<String>(),
            aparelho = doc.getString("aparelho").orEmpty(),
            dificuldade = doc.getString("dificuldade").orEmpty(),
            instrucoes = doc.getString("instrucoes").orEmpty(),
            video = doc.getString("video").orEmpty()
        )
    }
}
