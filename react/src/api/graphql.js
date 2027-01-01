const GRAPHQL_URL = 'http://localhost:8080/graphql'

/** Envoie une requête à la passerelle. Lève une erreur avec un message affichable si elle échoue. */
export async function graphql(query, variables = {}) {
  let reponse
  try {
    reponse = await fetch(GRAPHQL_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ query, variables }),
    })
  } catch {
    throw new Error('Le serveur ne répond pas.')
  }

  // GraphQL répond 200 même en cas d'erreur : il faut regarder le champ errors
  const { data, errors } = await reponse.json()
  if (errors) {
    throw new Error(errors.map((e) => e.message).join(', '))
  }
  return data
}
