// Le site appelle /api et /images sur sa propre adresse, puis ce relais les envoie a l'API du PC.
// Un telephone n'a donc jamais a connaitre l'adresse de l'API.
const api = `http://127.0.0.1:${process.env.SERVER_PORT || 8081}`;

export default {
  '/api': { target: api },
  '/images': { target: api },
};
