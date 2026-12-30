<?php

namespace App\Controllers;

class Home extends BaseController
{
    public function index()
    {
        if (\App\Libraries\Api::demandee()) {
            return \App\Libraries\Api::repondre(['tables' => config('Menu')->tables, 'utilisateur' => session('utilisateur')]);
        }

        return view('accueil');
    }
}
