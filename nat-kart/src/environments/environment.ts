/**
 * Adresses relatives : le site et l'API partagent la même adresse, sur le PC comme sur un téléphone.
 * Le relais vers l'API est proxy.conf.mjs avec START.bat, nginx.conf avec Docker.
 */
export const environment = {
    apiUrl: '/api',
    imageBaseUrl: '/images',
    mirrorSnapshotUrl: ''
};
