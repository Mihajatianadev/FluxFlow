<?php

namespace App\Filters;

use CodeIgniter\Filters\FilterInterface;
use CodeIgniter\HTTP\RequestInterface;
use CodeIgniter\HTTP\ResponseInterface;

/** Réserve une page aux personnes connectées. */
class FiltreAcces implements FilterInterface
{
    public function before(RequestInterface $request, $arguments = null)
    {
        if (session('utilisateur') === null) {
            return \App\Libraries\Api::demandee()
                ? \App\Libraries\Api::repondre(['erreurs' => ['Connectez-vous.']], 401)
                : redirect()->to(site_url('connexion'));
        }
        return null;
    }

    public function after(RequestInterface $request, ResponseInterface $response, $arguments = null)
    {
    }
}
