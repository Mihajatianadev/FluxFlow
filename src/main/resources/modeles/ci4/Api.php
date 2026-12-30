<?php

namespace App\Libraries;

/** Réponses JSON pour Vue et React (en-tête X-Api posé par Vite). */
class Api
{
    public static function demandee(): bool
    {
        return service('request')->hasHeader('X-Api');
    }

    public static function repondre(array $donnees, int $statut = 200)
    {
        return service('response')->setStatusCode($statut)->setJSON($donnees + ['jeton' => csrf_hash()]);
    }
}
