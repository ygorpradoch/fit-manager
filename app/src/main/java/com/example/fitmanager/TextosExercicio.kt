package com.example.fitmanager

// Texto padronizado para achar o exercício pelo nome: "Supino  Reto " e "supino reto" viram a mesma chave
fun chaveDoNome(nome: String): String =
    nome.trim().replace(Regex("\\s+"), " ").lowercase(LOCALE_BR)

// "youtube.com/watch?v=abc" vira "https://youtube.com/watch?v=abc"; texto vazio continua vazio
fun normalizarLink(texto: String): String {
    val link = texto.trim()
    if (link.isEmpty()) return ""
    return if (link.contains("://")) link else "https://$link"
}

// Devolve a lista de exercícios de um treino sem o exercício de nome igual à chave informada.
// Itens que não são mapas (ou não têm nome) são mantidos como estão.
fun semExercicio(lista: List<*>, chave: String): List<Any?> = lista.filter { item ->
    val nome = (item as? Map<*, *>)?.get("nome") as? String
    nome == null || chaveDoNome(nome) != chave
}
