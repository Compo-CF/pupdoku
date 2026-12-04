"""Create Pupdoku's Play in-app products and the Parade Pass subscription from android/play/products.json.

  python scripts/play/products.py --dry-run
  python scripts/play/products.py
  CI (no local login): gh workflow run play-setup.yml -R Compo-CF/pupdoku -f step=products

Keyless auth like play_publish.py (impersonates play-publisher@restaurantsfeed via your gcloud ADC).
Needs, in Play Console > Users and permissions for this app, the SA permission "Manage store
presence" (403 without it). Prices: USA base price converted to every region with Google's own
monetization.convertRegionPrices, so nothing is hand-maintained.
Copied from Ghostline 2026-12-04. Needs a build with the BILLING permission rolled out on a track first
(Neatly lesson), else Play refuses to create products. No free trial on the Parade Pass (iOS has none).
"""
import argparse, json, os, sys
from googleapiclient.discovery import build              # noqa: E402

PKG = "com.compofelice.pupdoku"
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
CAT = json.load(open(os.path.join(ROOT, "android", "play", "products.json"), encoding="utf-8"))


def credentials():
    if os.environ.get("GITHUB_ACTIONS"):  # keyless Workload Identity ADC (play-setup.yml)
        import google.auth
        return google.auth.default(scopes=["https://www.googleapis.com/auth/androidpublisher"])[0]
    sys.path.insert(0, os.path.expanduser("~/appstoreconnect"))
    from play_publish import get_credentials
    return get_credentials()


def money(usd):
    units, _, frac = usd.partition(".")
    return {"currencyCode": "USD", "units": units, "nanos": int((frac + "000000000")[:9])}


def regional(svc, usd):
    conv = svc.monetization().convertRegionPrices(packageName=PKG, body={"price": money(usd)}).execute()
    return conv  # {"convertedRegionPrices": {region: {"regionCode", "price", "taxAmount"}}, "regionVersion": {...}}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args()
    svc = build("androidpublisher", "v3", credentials=credentials(), cache_discovery=False)
    for p in CAT["products"]:
        conv = regional(svc, p["price"])
        regions = [{"regionCode": r, "price": v["price"], "availability": "AVAILABLE"}
                   for r, v in conv.get("convertedRegionPrices", {}).items() if r not in ("CN", "VN")]
        body = {"packageName": PKG, "productId": p["android"],
                "listings": [{"languageCode": "en-US", "title": p["name"], "description": p["desc"]}],
                "taxAndComplianceSettings": {},
                "purchaseOptions": [{"purchaseOptionId": "default", "buyOption": {"legacyCompatible": True,
                    "multiQuantityEnabled": False}, "regionalPricingAndAvailabilityConfigs": regions}]}
        print(f"+ {p['android']:<16} ${p['price']}  {len(regions)} regions")
        if a.dry_run:
            continue
        svc.monetization().onetimeproducts().patch(packageName=PKG, productId=p["android"], allowMissing=True,
            regionsVersion_version=conv["regionVersion"]["version"], updateMask="listings,purchaseOptions,taxAndComplianceSettings",
            body=body).execute()
        svc.monetization().onetimeproducts().purchaseOptions().batchUpdateStates(packageName=PKG, productId=p["android"],
            body={"requests": [{"activatePurchaseOptionRequest": {"packageName": PKG, "productId": p["android"],
                                                                  "purchaseOptionId": "default"}}]}).execute()
    sub = CAT["subscription"]
    plans = []
    for pl in sub["plans"]:
        conv = regional(svc, pl["price"])
        plans.append({"basePlanId": pl["android_base_plan"], "autoRenewingBasePlanType": {
            "billingPeriodDuration": "P1M" if pl["period"] == "ONE_MONTH" else "P1Y",
            "resubscribeState": "RESUBSCRIBE_STATE_ACTIVE", "prorationMode": "SUBSCRIPTION_PRORATION_MODE_CHARGE_ON_NEXT_BILLING_DATE"},
            "regionalConfigs": [{"regionCode": r, "price": v["price"], "newSubscriberAvailability": True}
                                for r, v in conv.get("convertedRegionPrices", {}).items() if r not in ("CN", "VN")]})
        version = conv["regionVersion"]["version"]
    body = {"packageName": PKG, "productId": sub["android_product"], "basePlans": plans,
            "listings": [{"languageCode": "en-US", "title": sub["group"], "benefits": sub["perks"][:4],
                          "description": sub["description"]}]}
    print(f"+ subscription {sub['android_product']} with base plans {[p['basePlanId'] for p in plans]}")
    if a.dry_run:
        return
    svc.monetization().subscriptions().create(packageName=PKG, productId=sub["android_product"],
        regionsVersion_version=version, body=body).execute()
    for pl in plans:
        svc.monetization().subscriptions().basePlans().activate(packageName=PKG, productId=sub["android_product"],
            basePlanId=pl["basePlanId"], body={}).execute()
    print("done")


if __name__ == "__main__":
    main()
