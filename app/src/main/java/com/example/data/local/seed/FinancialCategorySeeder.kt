package com.example.data.local.seed

import com.example.data.local.TransactionTrack
import com.example.data.local.entities.FinancialCategoryEntity

object FinancialCategorySeeder {

    fun buildDefaultCategories(farmerId: String): List<FinancialCategoryEntity> {
        val list = mutableListOf<FinancialCategoryEntity>()

        fun master(
            id: String,
            track: TransactionTrack,
            en: String,
            gu: String,
            hi: String,
            icon: String,
            leaves: List<Triple<String, String, String>>
        ) {
            list += FinancialCategoryEntity(
                categoryId = id,
                farmerId = farmerId,
                track = track,
                parentId = null,
                depth = 1,
                nameEn = en,
                nameGu = gu,
                nameHi = hi,
                iconName = icon,
                isSystemDefault = true
            )
            // Always provide a "General" quick-save fallback leaf inside every Master Folder
            list += FinancialCategoryEntity(
                categoryId = "${id}_general",
                farmerId = farmerId,
                track = track,
                parentId = id,
                depth = 2,
                nameEn = "General",
                nameGu = "સામાન્ય",
                nameHi = "सामान्य",
                iconName = icon,
                isVirtualLeaf = true,
                isSystemDefault = true
            )
            leaves.forEachIndexed { idx, (lEn, lGu, lHi) ->
                list += FinancialCategoryEntity(
                    categoryId = "${id}_leaf_${idx + 1}",
                    farmerId = farmerId,
                    track = track,
                    parentId = id,
                    depth = 2,
                    nameEn = lEn,
                    nameGu = lGu,
                    nameHi = lHi,
                    iconName = icon,
                    isSystemDefault = true
                )
            }
        }

        // 7 INCOME MASTERS
        master("inc_milk", TransactionTrack.INCOME, "Milk Sales", "દૂધ વેચાણ", "दूध बिक्री", "LocalDrink", listOf(
            Triple("Cooperative Society", "ડેરી મંડળી", "डेयरी समिति"),
            Triple("Direct Home / Loose", "છૂટક વેચાણ", "खुदरा बिक्री"),
            Triple("Bonus / Fat Arrears", "બોનસ / ભાવફેર", "बोनस")
        ))
        master("inc_livestock", TransactionTrack.INCOME, "Animal Sales", "પશુ વેચાણ", "पशु बिक्री", "Pets", listOf(
            Triple("Cow / Buffalo Sale", "ગાય / ભેંસ વેચાણ", "गाय / भैंस बिक्री"),
            Triple("Male Calf / Bull Sale", "વાછરડા વેચાણ", "बछड़ा बिक्री")
        ))
        master("inc_manure", TransactionTrack.INCOME, "Manure & Biogas", "ખાતર અને બાયોગેસ", "खाद व बायोगैस", "Eco", listOf(
            Triple("Organic Dung Manure", "દેશી ખાતર", "गोबर खाद"),
            Triple("Vermicompost", "વર્મીકમ્પોસ્ટ", "केंचुआ खाद")
        ))
        master("inc_products", TransactionTrack.INCOME, "Value-Added Dairy", "ઘી / માખણ / પનીર", "घी / मक्खन / पनीर", "ShoppingBag", listOf(
            Triple("Pure Bilona Ghee", "શુદ્ધ ઘી", "शुद्ध घी"),
            Triple("Curd & Buttermilk", "દહીં / છાશ", "दही / छाछ")
        ))
        master("inc_insurance", TransactionTrack.INCOME, "Insurance Settlements", "વીમા વળતર", "बीमा दावा भुगतान", "VerifiedUser", listOf(
            Triple("Death Claim Payout", "મૃત્યુ વીમા ક્લેમ", "मृत्यु दावा"),
            Triple("Disability Payout", "અપંગતા વળતર", "विकलांगता दावा")
        ))
        master("inc_subsidy", TransactionTrack.INCOME, "Govt Grants & Subsidies", "સરકારી સહાય", "सरकारी अनुदान", "AccountBalance", listOf(
            Triple("Shed / Chaff Cutter Subsidy", "તબેલા સહાય", "शेड अनुदान"),
            Triple("Milk Subsidy", "દૂધ સહાય", "दूध सब्सिडी")
        ))
        master("inc_other", TransactionTrack.INCOME, "Other Farm Income", "અન્ય આવક", "अन्य आय", "AttachMoney", listOf(
            Triple("Empty Feed Bags / Scrap", "બારદાન / ભંગાર", "खाली बोरी"),
            Triple("Stud Bull Service Fee", "સાંઢ સેવા ફી", "सांड सेवा शुल्क")
        ))

        // 12 EXPENSE MASTERS
        master("exp_feed", TransactionTrack.EXPENSE, "Feed & Concentrates", "દાણ અને ખોળ", "दाना और खली", "Grass", listOf(
            Triple("Cottonseed Cake (Kapasiya Khol)", "કપાસિયા ખોળ", "बिनौला खली"),
            Triple("Pelleted Cattle Feed", "દાણ / પાપડી", "संतुलित पशु आहार"),
            Triple("Maize / Bajra Crush", "મકાઈ / બાજરી ભરડું", "मक्का दलिया"),
            Triple("Transition Anionic Salt", "વિયાણ પૂર્વે ખનિજ મીઠું", "ब्यांत पूर्व नमक")
        ))
        master("exp_fodder", TransactionTrack.EXPENSE, "Green & Dry Fodder", "લીલો અને સૂકો ચારો", "हरा व सूखा चारा", "Forest", listOf(
            Triple("Green Lucerne / Jowar", "લીલો ચારો / રજકો", "हरा चारा / रिजका"),
            Triple("Dry Straw / Wheat Bhusa", "સૂકો ચારો / કડબ", "सूखा भूसा / कड़बी"),
            Triple("Maize Silage Bales", "સાઇલેજ", "साइलेज")
        ))
        master("exp_health", TransactionTrack.EXPENSE, "Veterinary & Health", "દવા અને સારવાર", "दवा और चिकित्सा", "MedicalServices", listOf(
            Triple("Vet Visit & Treatment", "ડૉક્ટર ફી અને સારવાર", "डॉक्टर फीस"),
            Triple("Vaccination Camp", "રસીકરણ", "टीकाकरण"),
            Triple("Deworming & Calcium", "કૃમિનાશક અને કેલ્શિયમ", "पेट की दवाई व कैल्शियम"),
            Triple("Pregnancy Loss Care", "ગર્ભપાત / પ્રોલેપ્સ સારવાર", "गर्भपात / प्रोलैप्स उपचार")
        ))
        master("exp_breeding", TransactionTrack.EXPENSE, "Breeding & AI", "બીજદાન (AI)", "गर्भाधान (AI)", "Science", listOf(
            Triple("AI Straw & Technician Fee", "કૃત્રિમ બીજદાન ફી", "कृत्रिम गर्भाधान शुल्क"),
            Triple("Sexed Semen Straw", "સેક્સ્ડ સીમેન", "सेक्स्ड सीमेन")
        ))
        master("exp_livestock", TransactionTrack.EXPENSE, "Animal Purchase", "નવું પશુ ખરીદી", "पशु खरीद", "Pets", listOf(
            Triple("Milking Cow / Buffalo", "દૂધાળું પશુ ખરીદી", "दुधारू पशु खरीद"),
            Triple("Heifer / Calf Purchase", "વાછરડી / પાડી ખરીદી", "बछिया खरीद")
        ))
        master("exp_labor", TransactionTrack.EXPENSE, "Farm Labor & Wages", "મજૂરી અને પગાર", "मजदूरी व वेतन", "Engineering", listOf(
            Triple("Monthly Milker Salary", "માણસનો પગાર", "मासिक वेतन"),
            Triple("Daily Harvest / Cleaning Wage", "દૈનિક મજૂરી", "दैनिक मजदूरी")
        ))
        master("exp_utilities", TransactionTrack.EXPENSE, "Electricity, Water & Fuel", "વીજળી અને પાણી", "बिजली और पानी", "Bolt", listOf(
            Triple("Shed Electricity Bill", "વીજળી બિલ", "बिजली बिल"),
            Triple("Diesel / Transport Fuel", "ડીઝલ / વાહન ભાડું", "डीजल व परिवहन")
        ))
        master("exp_equipment", TransactionTrack.EXPENSE, "Equipment & Repairs", "સાધનો અને સમારકામ", "उपकरण और मरम्मत", "Build", listOf(
            Triple("Milking Machine & Cans", "મિલ્કિંગ મશીન / કેન", "मिल्किंग मशीन"),
            Triple("Chaff Cutter Maintenance", "ચાફ કટર રીપેર", "चारे की मशीन")
        ))
        master("exp_shed", TransactionTrack.EXPENSE, "Shed Infrastructure & Cleaning", "તબેલો અને સફાઈ", "शेड व सफाई", "HomeWork", listOf(
            Triple("Rubber Mats & Shade Net", "રબર મેટ / નેટ", "रबर मैट"),
            Triple("Disinfectant & Lime", "ચૂનો અને જંતુનાશક", "चूना व कीटनाशक")
        ))
        master("exp_insurance", TransactionTrack.EXPENSE, "Insurance Premiums", "પશુ વીમા પ્રીમિયમ", "पशु बीमा प्रीमियम", "Shield", listOf(
            Triple("Annual Policy Premium", "વાર્ષિક વીમા પ્રીમિયમ", "वार्षिक प्रीमियम")
        ))
        master("exp_interest", TransactionTrack.EXPENSE, "Loan Interest & Bank Charges", "વ્યાજ અને બેંક ચાર્જ", "ब्याज और बैंक शुल्क", "AccountBalanceWallet", listOf(
            Triple("KCC / Dairy Loan Interest", "KCC લોન વ્યાજ", "केसीसी ब्याज")
        ))
        master("exp_misc", TransactionTrack.EXPENSE, "Miscellaneous Expense", "પરચુરણ ખર્ચ", "विविध खर्च", "Receipt", listOf(
            Triple("Ear Tags & Supplies", "ઇયર ટેગ અને સ્ટેશનરી", "ईयर टैग व सामग्री")
        ))

        // 5 DEBT / LOAN MASTERS (P&L Excluded)
        master("dbt_feed_udhar", TransactionTrack.DEBT_LOAN, "Feed & Store Udhar", "દાણ ઉધાર બાકી", "दाना उधार", "Storefront", listOf(
            Triple("Agro Store Payable", "એગ્રો દુકાન બાકી", "दुकान बकाया")
        ))
        master("dbt_coop_advance", TransactionTrack.DEBT_LOAN, "Dairy Society Advance", "મંડળી ઉપાડ / લોન", "डेयरी एडवांस", "Savings", listOf(
            Triple("Co-op Feed Advance", "મંડળી ખાણદાણ ઉપાડ", "समिति एडवांस")
        ))
        master("dbt_kcc_bank", TransactionTrack.DEBT_LOAN, "Bank / KCC Dairy Loan", "બેંક / KCC લોન", "बैंक / KCC ऋण", "AccountBalance", listOf(
            Triple("Kisan Credit Card", "કિસાન ક્રેડિટ કાર્ડ", "किसान क्रेडिट कार्ड")
        ))
        master("dbt_vet_udhar", TransactionTrack.DEBT_LOAN, "Vet / Vendor Payable", "ડૉક્ટર / વેપારી બાકી", "डॉक्टर बकाया", "MedicalInformation", listOf(
            Triple("Vet Credit Bill", "ડૉક્ટર બાકી બિલ", "डॉक्टर उधार")
        ))
        master("dbt_milk_receivable", TransactionTrack.DEBT_LOAN, "Customer / Milk Receivable", "ગ્રાહક પાસેથી લેણું", "ग्राहक बकाया लेना", "Payments", listOf(
            Triple("Monthly Home Bandhan Due", "માસિક ગ્રાહક લેણું", "मासिक दूध बकाया")
        ))

        return list
    }
}
