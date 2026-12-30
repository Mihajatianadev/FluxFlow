<?php

namespace App\Models;

use CodeIgniter\Model;

abstract class CrudModel extends Model
{
    /** Colonne affichée pour désigner une ligne ('' : son numéro). */
    public string $libelle = '';

    /** @return array<int, string> id => texte, pour les listes de choix. */
    public function options(): array
    {
        $options = [];
        foreach ($this->orderBy($this->libelle !== '' ? $this->libelle : 'id')->findAll() as $ligne) {
            $options[$ligne['id']] = $this->libelle !== '' ? (string) $ligne[$this->libelle] : '#' . $ligne['id'];
        }

        return $options;
    }
}
