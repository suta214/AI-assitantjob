package com.jobagent.campaign;

/** SEARCH_ONLY : recherche et analyse ; ASSISTED (defaut) : dossier prepare puis validation humaine ;
 *  AUTOMATIC : envoi sur les canaux autorises, selon les regles approuvees. */
public enum CampaignMode { SEARCH_ONLY, ASSISTED, AUTOMATIC }
